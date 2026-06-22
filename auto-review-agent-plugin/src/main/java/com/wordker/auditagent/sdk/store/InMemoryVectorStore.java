package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import java.util.Comparator;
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
                .sorted(Comparator.comparingDouble((VectorRecord record) -> cosine(request.vector(), record.vector())).reversed())
                .limit(limit)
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
