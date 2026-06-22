package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryVectorStore implements VectorStore {
    private final Map<String, VectorRecord> records = new ConcurrentHashMap<>();

    @Override
    public void upsert(VectorRecord record) {
        if (record == null || record.id() == null || record.id().isBlank()) {
            return;
        }
        records.put(record.id(), record);
    }

    public void remove(String id) {
        if (id != null) {
            records.remove(id);
        }
    }

    @Override
    public List<VectorRecord> search(VectorSearchRequest request) {
        int limit = request.limit() > 0 ? request.limit() : 10;
        return records.values().stream()
                .filter(record -> matchesTenant(request.tenantId(), record))
                .filter(record -> matchesModel(request.model(), record))
                .filter(record -> matchesAttributes(request.attributes(), record))
                .sorted(Comparator.comparingDouble((VectorRecord record) -> cosine(request.vector(), record.vector())).reversed())
                .limit(limit)
                .map(record -> withSemanticScore(record, cosine(request.vector(), record.vector())))
                .toList();
    }

    private boolean matchesTenant(String tenantId, VectorRecord record) {
        return tenantId == null || tenantId.isBlank()
                || record.tenantId() == null || tenantId.equals(record.tenantId());
    }

    private boolean matchesModel(String model, VectorRecord record) {
        return model == null || model.isBlank()
                || record.model() == null || model.equals(record.model());
    }

    private boolean matchesAttributes(Map<String, Object> attributes, VectorRecord record) {
        if (attributes == null || attributes.isEmpty()) {
            return true;
        }
        return matchesAttribute(attributes, "scene", metadataValue(record, "scene"))
                && matchesAttribute(attributes, "category", metadataValue(record, "category"))
                && matchesAttribute(attributes, "riskType", metadataValue(record, "riskType"))
                && matchesAttribute(attributes, "language", metadataValue(record, "language"))
                && matchesAttribute(attributes, "severity", metadataValue(record, "severity"))
                && matchesAttribute(attributes, "sourceType", record.sourceType());
    }

    private boolean matchesAttribute(Map<String, Object> attributes, String key, String actual) {
        Object expected = attributes.get(key);
        if (expected == null) {
            return true;
        }
        if (expected instanceof Iterable<?> values) {
            for (Object value : values) {
                if (matchesSingleAttribute(value, actual)) {
                    return true;
                }
            }
            return false;
        }
        return matchesSingleAttribute(expected, actual);
    }

    private boolean matchesSingleAttribute(Object expected, String actual) {
        if (expected == null) {
            return true;
        }
        String value = String.valueOf(expected);
        return value.isBlank() || value.equalsIgnoreCase(actual != null ? actual : "");
    }

    private String metadataValue(VectorRecord record, String key) {
        Object value = record.metadata().get(key);
        return value != null ? String.valueOf(value) : "";
    }

    private VectorRecord withSemanticScore(VectorRecord record, double semanticScore) {
        Map<String, Object> metadata = new HashMap<>(record.metadata());
        metadata.put("semanticScore", semanticScore);
        return new VectorRecord(record.tenantId(), record.id(), record.sourceType(), record.sourceId(),
                record.title(), record.content(), record.model(), record.vector(), metadata);
    }

    private double cosine(List<Double> a, List<Double> b) {
        int n = Math.min(a != null ? a.size() : 0, b != null ? b.size() : 0);
        if (n == 0) {
            return 0d;
        }
        double dot = 0d;
        double magA = 0d;
        double magB = 0d;
        for (int i = 0; i < n; i++) {
            dot += a.get(i) * b.get(i);
            magA += a.get(i) * a.get(i);
            magB += b.get(i) * b.get(i);
        }
        if (magA == 0d || magB == 0d) {
            return 0d;
        }
        return dot / (Math.sqrt(magA) * Math.sqrt(magB));
    }
}
