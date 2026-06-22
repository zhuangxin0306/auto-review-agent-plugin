package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.provider.HashingEmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class VectorStorePolicyRetriever implements PolicyRetriever {
    private final VectorStore vectorStore;
    private final EmbeddingModelClient embeddingModelClient;
    private final String embeddingModel;
    private final String retrieverName;
    private final Options options;

    public VectorStorePolicyRetriever(VectorStore vectorStore,
                                      EmbeddingModelClient embeddingModelClient,
                                      String embeddingModel) {
        this(vectorStore, embeddingModelClient, embeddingModel, "vector-store");
    }

    public VectorStorePolicyRetriever(VectorStore vectorStore,
                                      EmbeddingModelClient embeddingModelClient,
                                      String embeddingModel,
                                      String retrieverName) {
        this(vectorStore, embeddingModelClient, embeddingModel, retrieverName, new Options());
    }

    public VectorStorePolicyRetriever(VectorStore vectorStore,
                                      EmbeddingModelClient embeddingModelClient,
                                      String embeddingModel,
                                      String retrieverName,
                                      Options options) {
        this.vectorStore = vectorStore;
        this.embeddingModelClient = embeddingModelClient;
        this.embeddingModel = embeddingModel != null && !embeddingModel.isBlank()
                ? embeddingModel
                : HashingEmbeddingModelClient.DEFAULT_MODEL;
        this.retrieverName = retrieverName != null && !retrieverName.isBlank() ? retrieverName : "vector-store";
        this.options = options != null ? options : new Options();
    }

    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        if (vectorStore == null || embeddingModelClient == null) {
            return List.of();
        }
        long start = System.currentTimeMillis();
        int topK = Math.max(1, request.limit());
        int candidateK = Math.max(topK * options.candidateMultiplier(), options.minCandidateK());
        List<Double> queryVector = embeddingModelClient.embed(new EmbeddingModelClient.EmbeddingRequest(
                request.tenantId(), embeddingModel, request.query())).vector();
        List<VectorRecord> candidates = vectorStore.search(new VectorStore.VectorSearchRequest(
                        request.tenantId(),
                        embeddingModel,
                        queryVector,
                        candidateK,
                        request.attributes()));
        long latencyMillis = System.currentTimeMillis() - start;
        return candidates
                .stream()
                .map(record -> toRetrievedPolicy(record, request.query(), topK, candidateK,
                        request.attributes(), latencyMillis))
                .sorted((left, right) -> Double.compare(right.score(), left.score()))
                .limit(topK)
                .toList();
    }

    private RetrievedPolicy toRetrievedPolicy(VectorRecord record, String query, int topK, int candidateK,
                                              Map<String, Object> filter, long latencyMillis) {
        double semantic = numberValue(record.metadata().get("semanticScore"), 0d);
        double keyword = keywordScore(query, record);
        double metadataMatch = metadataMatchScore(filter, record);
        double severityBoost = "HIGH".equalsIgnoreCase(stringValue(record.metadata().get("severity")))
                ? options.highSeverityBoost()
                : 0d;
        double finalScore = semantic * options.semanticWeight()
                + keyword * options.keywordWeight()
                + metadataMatch * options.metadataWeight()
                + severityBoost;
        Map<String, Object> metadata = new HashMap<>(record.metadata());
        metadata.putIfAbsent("retriever", retrieverName);
        metadata.put("score", finalScore);
        metadata.put("semanticScore", semantic);
        metadata.put("keywordScore", keyword);
        metadata.put("metadataMatchScore", metadataMatch);
        metadata.put("severityBoost", severityBoost);
        metadata.put("rerankDebug", Map.of(
                "semanticWeight", options.semanticWeight(),
                "keywordWeight", options.keywordWeight(),
                "metadataWeight", options.metadataWeight(),
                "highSeverityBoost", options.highSeverityBoost(),
                "candidateK", candidateK));
        return new RetrievedPolicy(
                record.sourceType() != null ? record.sourceType() : "DOCUMENT",
                record.sourceId() != null ? record.sourceId() : record.id(),
                record.title(),
                trim("[" + retrieverName + "] keyword=" + round(keyword)
                        + ", semantic=" + round(semantic)
                        + severityText(record)
                        + "\n" + nullToEmpty(record.content()), 3500),
                finalScore,
                metadata,
                query,
                topK,
                candidateK,
                semantic,
                keyword,
                filter,
                latencyMillis,
                retrieverName);
    }

    private double keywordScore(String query, VectorRecord record) {
        if (query == null || query.isBlank()) {
            return 0.1d;
        }
        String haystack = (nullToEmpty(record.title()) + " "
                + nullToEmpty(record.content()) + " "
                + stringValue(record.metadata().get("severity"))).toLowerCase(Locale.ROOT);
        String[] tokens = query.toLowerCase(Locale.ROOT).split("\\s+");
        double score = 0d;
        for (String token : tokens) {
            if (token.length() >= 2 && haystack.contains(token)) {
                score += 1.0d / tokens.length;
            }
        }
        return Math.min(1.0d, score);
    }

    private double metadataMatchScore(Map<String, Object> filter, VectorRecord record) {
        if (filter == null || filter.isEmpty()) {
            return 0d;
        }
        int expected = 0;
        int matched = 0;
        for (String key : List.of("scene", "category", "riskType", "language", "severity", "sourceType")) {
            Object value = filter.get(key);
            if (value == null || String.valueOf(value).isBlank()) {
                continue;
            }
            expected++;
            String actual = "sourceType".equals(key) ? record.sourceType() : stringValue(record.metadata().get(key));
            if (String.valueOf(value).equalsIgnoreCase(actual != null ? actual : "")) {
                matched++;
            }
        }
        return expected == 0 ? 0d : (double) matched / (double) expected;
    }

    private String severityText(VectorRecord record) {
        String severity = stringValue(record.metadata().get("severity"));
        return severity.isBlank() ? "" : ", severity=" + severity;
    }

    private double numberValue(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String stringValue(Object value) {
        return value != null ? String.valueOf(value) : "";
    }

    private double round(double value) {
        return Math.round(value * 1000d) / 1000d;
    }

    private String trim(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    public static class Options {
        private int candidateMultiplier = 10;
        private int minCandidateK = 30;
        private double semanticWeight = 0.55d;
        private double keywordWeight = 0.25d;
        private double metadataWeight = 0.15d;
        private double highSeverityBoost = 0.05d;

        public int candidateMultiplier() {
            return candidateMultiplier;
        }

        public Options candidateMultiplier(int candidateMultiplier) {
            this.candidateMultiplier = Math.max(1, candidateMultiplier);
            return this;
        }

        public int minCandidateK() {
            return minCandidateK;
        }

        public Options minCandidateK(int minCandidateK) {
            this.minCandidateK = Math.max(1, minCandidateK);
            return this;
        }

        public double semanticWeight() {
            return semanticWeight;
        }

        public Options semanticWeight(double semanticWeight) {
            this.semanticWeight = Math.max(0d, semanticWeight);
            return this;
        }

        public double keywordWeight() {
            return keywordWeight;
        }

        public Options keywordWeight(double keywordWeight) {
            this.keywordWeight = Math.max(0d, keywordWeight);
            return this;
        }

        public double metadataWeight() {
            return metadataWeight;
        }

        public Options metadataWeight(double metadataWeight) {
            this.metadataWeight = Math.max(0d, metadataWeight);
            return this;
        }

        public double highSeverityBoost() {
            return highSeverityBoost;
        }

        public Options highSeverityBoost(double highSeverityBoost) {
            this.highSeverityBoost = Math.max(0d, highSeverityBoost);
            return this;
        }
    }
}
