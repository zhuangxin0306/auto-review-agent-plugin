package com.wordker.auditagent.sdk.provider;

import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CompositePolicyRetriever implements PolicyRetriever {
    private final List<PolicyRetriever> retrievers;

    public CompositePolicyRetriever(List<PolicyRetriever> retrievers) {
        this.retrievers = retrievers != null
                ? retrievers.stream().filter(retriever -> retriever != null && retriever != this).toList()
                : List.of();
    }

    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        if (retrievers.isEmpty()) {
            return List.of();
        }
        Map<String, RetrievedPolicy> merged = new LinkedHashMap<>();
        for (PolicyRetriever retriever : retrievers) {
            try {
                List<RetrievedPolicy> policies = retriever.retrieve(request);
                if (policies == null) {
                    continue;
                }
                for (RetrievedPolicy policy : policies) {
                    if (policy != null) {
                        merged.merge(key(policy), policy, this::higherScore);
                    }
                }
            } catch (Exception ignored) {
                // One failing retriever must not hide policies from the remaining delegates.
            }
        }
        return merged.values().stream()
                .sorted(Comparator.comparingDouble(RetrievedPolicy::score).reversed())
                .limit(Math.max(1, request.limit()))
                .toList();
    }

    public List<PolicyRetriever> retrievers() {
        return retrievers;
    }

    private RetrievedPolicy higherScore(RetrievedPolicy existing, RetrievedPolicy candidate) {
        return candidate.score() > existing.score() ? candidate : existing;
    }

    private String key(RetrievedPolicy policy) {
        return nullToEmpty(policy.sourceType()) + ":" + nullToEmpty(policy.sourceId());
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }
}
