package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.model.rag.DocumentChunk;
import com.wordker.auditagent.sdk.spi.store.DocumentStore;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InMemoryTfIdfPolicyRetriever implements PolicyRetriever {
    private static final int CORPUS_LIMIT = 10_000;

    private final DocumentStore documentStore;

    public InMemoryTfIdfPolicyRetriever(DocumentStore documentStore) {
        this.documentStore = documentStore;
    }

    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        if (documentStore == null) {
            return List.of();
        }
        long start = System.currentTimeMillis();
        int topK = Math.max(1, request.limit());
        List<DocumentChunk> documents = documentStore.search(new DocumentStore.DocumentSearchRequest(
                request.tenantId(), request.query(), CORPUS_LIMIT, request.attributes()));
        Map<String, Double> idf = idf(documents);
        long latencyMillis = System.currentTimeMillis() - start;
        return documents.stream()
                .map(document -> score(request.query(), document, idf, topK, documents.size(),
                        request.attributes(), latencyMillis))
                .sorted(Comparator.comparingDouble(ScoredPolicy::score).reversed())
                .limit(topK)
                .map(ScoredPolicy::retrieved)
                .toList();
    }

    private ScoredPolicy score(String query, DocumentChunk document, Map<String, Double> idf, int topK,
                               int candidateK, Map<String, Object> filter, long latencyMillis) {
        double keyword = keywordScore(query, document);
        double vector = tfIdfVectorScore(query, document, idf);
        double severityBoost = "HIGH".equalsIgnoreCase(document.metadataValue("severity")) ? 0.20d : 0d;
        double finalScore = keyword * 0.40d + vector * 0.60d + severityBoost;
        RetrievedPolicy retrieved = new RetrievedPolicy(
                document.sourceType() != null ? document.sourceType() : "DOCUMENT",
                document.sourceId() != null ? document.sourceId() : document.id(),
                document.title(),
                trim("[tfidf-hybrid] keyword=" + round(keyword)
                        + ", semantic=" + round(vector)
                        + severityText(document)
                        + "\n" + nullToEmpty(document.content()), 3500),
                finalScore,
                metadata(document, finalScore),
                query,
                topK,
                candidateK,
                vector,
                keyword,
                filter,
                latencyMillis,
                "tfidf");
        return new ScoredPolicy(retrieved, finalScore);
    }

    private Map<String, Object> metadata(DocumentChunk document, double score) {
        Map<String, Object> metadata = new HashMap<>(document.metadata());
        metadata.putIfAbsent("retriever", "tfidf");
        metadata.putIfAbsent("documentId", document.id());
        metadata.put("score", score);
        return metadata;
    }

    private Map<String, Double> idf(List<DocumentChunk> documents) {
        Map<String, Integer> df = new HashMap<>();
        for (DocumentChunk document : documents) {
            tokenVector(document.searchableText()).keySet().forEach(token -> df.merge(token, 1, Integer::sum));
        }
        Map<String, Double> idf = new HashMap<>();
        for (Map.Entry<String, Integer> entry : df.entrySet()) {
            idf.put(entry.getKey(), Math.log((double) Math.max(1, documents.size()) / (1.0d + entry.getValue())));
        }
        return idf;
    }

    private double keywordScore(String query, DocumentChunk document) {
        if (query == null || query.isBlank()) {
            return 0.1d;
        }
        String haystack = document.searchableText().toLowerCase(Locale.ROOT);
        String[] tokens = query.toLowerCase(Locale.ROOT).split("\\s+");
        double score = 0d;
        for (String token : tokens) {
            if (token.length() >= 2 && haystack.contains(token)) {
                score += 1.0d / tokens.length;
            }
        }
        return Math.min(1.0d, score);
    }

    private double tfIdfVectorScore(String query, DocumentChunk document, Map<String, Double> idf) {
        if (query == null || query.isBlank()) {
            return 0.05d;
        }
        Map<String, Double> qVec = tfIdfVector(query, idf);
        Map<String, Double> pVec = tfIdfVector(document.searchableText(), idf);
        if (qVec.isEmpty() || pVec.isEmpty()) {
            return 0d;
        }
        double dot = 0d;
        for (Map.Entry<String, Double> entry : qVec.entrySet()) {
            dot += entry.getValue() * pVec.getOrDefault(entry.getKey(), 0d);
        }
        double denominator = magnitude(qVec) * magnitude(pVec);
        return denominator == 0d ? 0d : dot / denominator;
    }

    private Map<String, Double> tfIdfVector(String text, Map<String, Double> idf) {
        Map<String, Double> vector = new HashMap<>();
        tokenVector(text).forEach((token, count) -> vector.put(token, count * idf.getOrDefault(token, 0.1d)));
        return vector;
    }

    private Map<String, Integer> tokenVector(String text) {
        Map<String, Integer> vector = new HashMap<>();
        if (text == null) {
            return vector;
        }
        for (String token : text.toLowerCase(Locale.ROOT).split("[^\\p{IsHan}a-z0-9]+")) {
            if (token.length() >= 2) {
                vector.merge(token, 1, Integer::sum);
            }
        }
        return vector;
    }

    private double magnitude(Map<String, Double> vector) {
        double sum = 0d;
        for (Double value : vector.values()) {
            sum += value * value;
        }
        return Math.sqrt(sum);
    }

    private String severityText(DocumentChunk document) {
        String severity = document.metadataValue("severity");
        return severity.isBlank() ? "" : ", severity=" + severity;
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

    private record ScoredPolicy(RetrievedPolicy retrieved, double score) {
    }
}
