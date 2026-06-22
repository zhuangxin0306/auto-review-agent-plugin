package com.wordker.auditagent.sdk.model.rag;

import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.List;
import java.util.Map;

public record RetrievalTrace(
        String query,
        int topK,
        int candidateK,
        Map<String, Object> filter,
        long latencyMillis,
        String retrieverName,
        List<PolicyRetriever.RetrievedPolicy> policies
) {
    public RetrievalTrace {
        filter = filter != null ? Map.copyOf(filter) : Map.of();
        policies = policies != null ? List.copyOf(policies) : List.of();
    }
}
