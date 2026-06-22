package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.model.rag.DocumentChunk;
import com.wordker.auditagent.sdk.spi.store.DocumentStore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryDocumentStore implements DocumentStore {
    private final Map<String, DocumentChunk> documents = new ConcurrentHashMap<>();

    public void upsert(DocumentChunk document) {
        if (document == null || document.id() == null || document.id().isBlank()) {
            return;
        }
        documents.put(document.id(), document);
    }

    public void remove(String id) {
        if (id != null) {
            documents.remove(id);
        }
    }

    public List<DocumentChunk> all() {
        return List.copyOf(documents.values());
    }

    @Override
    public List<DocumentChunk> search(DocumentSearchRequest request) {
        int limit = request.limit() > 0 ? request.limit() : Integer.MAX_VALUE;
        String query = request.query() != null ? request.query().toLowerCase() : "";
        return documents.values().stream()
                .filter(document -> matchesTenant(request.tenantId(), document))
                .filter(document -> matchesAttributes(request.attributes(), document))
                .sorted(Comparator.comparingDouble((DocumentChunk document) -> keywordScore(query, document)).reversed())
                .limit(limit)
                .toList();
    }

    private boolean matchesTenant(String tenantId, DocumentChunk document) {
        return tenantId == null || tenantId.isBlank()
                || document.tenantId() == null || tenantId.equals(document.tenantId());
    }

    private boolean matchesAttributes(Map<String, Object> attributes, DocumentChunk document) {
        if (attributes == null || attributes.isEmpty()) {
            return true;
        }
        return matchesAttribute(attributes, "scene", document.metadataValue("scene"))
                && matchesAttribute(attributes, "category", document.category())
                && matchesAttribute(attributes, "riskType", document.metadataValue("riskType"))
                && matchesAttribute(attributes, "language", document.metadataValue("language"))
                && matchesAttribute(attributes, "severity", document.metadataValue("severity"))
                && matchesAttribute(attributes, "sourceType", document.sourceType());
    }

    private boolean matchesAttribute(Map<String, Object> attributes, String key, String actual) {
        Object expected = attributes.get(key);
        if (expected == null) {
            return true;
        }
        String value = String.valueOf(expected);
        return value.isBlank() || value.equalsIgnoreCase(actual != null ? actual : "");
    }

    private double keywordScore(String query, DocumentChunk document) {
        if (query.isBlank()) {
            return 0d;
        }
        String haystack = document.searchableText().toLowerCase();
        List<String> tokens = tokens(query);
        if (tokens.isEmpty()) {
            return 0d;
        }
        double score = 0d;
        for (String token : tokens) {
            if (haystack.contains(token)) {
                score += 1.0d / tokens.size();
            }
        }
        return score;
    }

    private List<String> tokens(String text) {
        List<String> result = new ArrayList<>();
        for (String token : text.toLowerCase().split("[^\\p{IsHan}a-z0-9]+")) {
            if (token.length() >= 2) {
                result.add(token);
            }
        }
        return result;
    }
}
