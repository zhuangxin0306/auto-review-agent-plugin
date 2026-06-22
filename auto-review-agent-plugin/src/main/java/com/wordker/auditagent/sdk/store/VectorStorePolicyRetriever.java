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

    public VectorStorePolicyRetriever(VectorStore vectorStore,
                                      EmbeddingModelClient embeddingModelClient,
                                      String embeddingModel) {
        this(vectorStore, embeddingModelClient, embeddingModel, "vector-store");
    }

    public VectorStorePolicyRetriever(VectorStore vectorStore,
                                      EmbeddingModelClient embeddingModelClient,
                                      String embeddingModel,
                                      String retrieverName) {
        this.vectorStore = vectorStore;
        this.embeddingModelClient = embeddingModelClient;
        this.embeddingModel = embeddingModel != null && !embeddingModel.isBlank()
                ? embeddingModel
                : HashingEmbeddingModelClient.DEFAULT_MODEL;
        this.retrieverName = retrieverName != null && !retrieverName.isBlank() ? retrieverName : "vector-store";
    }

    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        if (vectorStore == null || embeddingModelClient == null) {
            return List.of();
        }
        List<Double> queryVector = embeddingModelClient.embed(new EmbeddingModelClient.EmbeddingRequest(
                request.tenantId(), embeddingModel, request.query())).vector();
        return vectorStore.search(new VectorStore.VectorSearchRequest(
                        request.tenantId(),
                        embeddingModel,
                        queryVector,
                        Math.max(Math.max(1, request.limit()) * 5, 20),
                        request.attributes()))
                .stream()
                .map(record -> toRetrievedPolicy(record, request.query()))
                .sorted((left, right) -> Double.compare(right.score(), left.score()))
                .limit(Math.max(1, request.limit()))
                .toList();
    }

    private RetrievedPolicy toRetrievedPolicy(VectorRecord record, String query) {
        double semantic = numberValue(record.metadata().get("semanticScore"), 0d);
        double keyword = keywordScore(query, record);
        double severityBoost = "HIGH".equalsIgnoreCase(stringValue(record.metadata().get("severity"))) ? 0.20d : 0d;
        double finalScore = semantic * 0.65d + keyword * 0.25d + severityBoost;
        Map<String, Object> metadata = new HashMap<>(record.metadata());
        metadata.putIfAbsent("retriever", retrieverName);
        metadata.put("score", finalScore);
        return new RetrievedPolicy(
                record.sourceType() != null ? record.sourceType() : "DOCUMENT",
                record.sourceId() != null ? record.sourceId() : record.id(),
                record.title(),
                trim("[" + retrieverName + "] keyword=" + round(keyword)
                        + ", semantic=" + round(semantic)
                        + severityText(record)
                        + "\n" + nullToEmpty(record.content()), 3500),
                finalScore,
                metadata);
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
}
