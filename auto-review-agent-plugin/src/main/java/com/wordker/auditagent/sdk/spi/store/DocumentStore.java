package com.wordker.auditagent.sdk.spi.store;

import com.wordker.auditagent.sdk.model.rag.DocumentChunk;
import java.util.List;
import java.util.Map;

public interface DocumentStore {
    List<DocumentChunk> search(DocumentSearchRequest request);

    record DocumentSearchRequest(
            String tenantId,
            String query,
            int limit,
            Map<String, Object> attributes
    ) {
        public DocumentSearchRequest {
            attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
        }
    }
}
