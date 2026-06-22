package com.wordker.auditagent.sdk.spi.store;

import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import java.util.List;
import java.util.Map;

public interface VectorStore {
    void upsert(VectorRecord record);

    List<VectorRecord> search(VectorSearchRequest request);

    record VectorSearchRequest(
            String tenantId,
            String model,
            List<Double> vector,
            int limit,
            Map<String, Object> attributes
    ) {
        public VectorSearchRequest {
            vector = vector != null ? List.copyOf(vector) : List.of();
            attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
        }
    }
}
