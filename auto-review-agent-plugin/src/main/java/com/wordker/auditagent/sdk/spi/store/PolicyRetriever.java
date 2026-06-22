package com.wordker.auditagent.sdk.spi.store;

import java.util.List;
import java.util.Map;

public interface PolicyRetriever {
    List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request);

    record PolicyRetrievalRequest(
            String tenantId,
            String query,
            int limit,
            Map<String, Object> attributes
    ) {
        public PolicyRetrievalRequest {
            attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
        }
    }

    record RetrievedPolicy(
            String sourceType,
            String sourceId,
            String title,
            String content,
            double score,
            Map<String, Object> metadata
    ) {
        public RetrievedPolicy {
            metadata = metadata != null ? Map.copyOf(metadata) : Map.of();
        }
    }
}