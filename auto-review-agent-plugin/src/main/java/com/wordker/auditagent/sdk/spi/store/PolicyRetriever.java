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
            Map<String, Object> metadata,
            String query,
            int topK,
            int candidateK,
            Double semanticScore,
            Double keywordScore,
            Map<String, Object> filter,
            long latencyMillis,
            String retrieverName
    ) {
        public RetrievedPolicy(String sourceType,
                               String sourceId,
                               String title,
                               String content,
                               double score,
                               Map<String, Object> metadata) {
            this(sourceType, sourceId, title, content, score, metadata,
                    null, 0, 0, null, null, Map.of(), 0L, null);
        }

        public RetrievedPolicy {
            metadata = metadata != null ? Map.copyOf(metadata) : Map.of();
            filter = filter != null ? Map.copyOf(filter) : Map.of();
        }
    }
}
