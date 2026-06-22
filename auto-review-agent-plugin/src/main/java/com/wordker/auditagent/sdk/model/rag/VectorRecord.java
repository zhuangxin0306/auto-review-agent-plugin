package com.wordker.auditagent.sdk.model.rag;

import java.util.List;
import java.util.Map;

public record VectorRecord(
        String tenantId,
        String id,
        String sourceType,
        String sourceId,
        String title,
        String content,
        String model,
        List<Double> vector,
        Map<String, Object> metadata
) {
    public VectorRecord {
        vector = vector != null ? List.copyOf(vector) : List.of();
        metadata = metadata != null ? Map.copyOf(metadata) : Map.of();
    }
}
