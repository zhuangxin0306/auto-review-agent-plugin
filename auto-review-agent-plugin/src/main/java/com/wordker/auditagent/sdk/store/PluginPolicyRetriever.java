package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.spi.policy.DefaultPolicy;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PluginPolicyRetriever implements PolicyRetriever {
    private final List<DefaultPolicy> policies;

    public PluginPolicyRetriever(List<DefaultPolicy> policies) {
        this.policies = policies != null ? policies.stream().filter(policy -> policy != null).toList() : List.of();
    }

    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        if (policies.isEmpty()) {
            return List.of();
        }
        long start = System.currentTimeMillis();
        int limit = Math.max(1, request.limit());
        long latencyMillis = System.currentTimeMillis() - start;
        return policies.stream()
                .map(policy -> new ScoredPolicy(policy, score(request.query(), policy)))
                .sorted(Comparator.comparingDouble(ScoredPolicy::score).reversed())
                .limit(limit)
                .map(scored -> toRetrieved(scored.policy(), scored.score(), request.query(), limit,
                        policies.size(), request.attributes(), latencyMillis))
                .toList();
    }

    public List<DefaultPolicy> policies() {
        return policies;
    }

    private RetrievedPolicy toRetrieved(DefaultPolicy policy, double score, String query, int topK, int candidateK,
                                        Map<String, Object> filter, long latencyMillis) {
        return new RetrievedPolicy(
                "PLUGIN_POLICY",
                sourceId(policy),
                policy.title(),
                content(policy),
                score,
                metadata(policy, score),
                query,
                topK,
                candidateK,
                null,
                score,
                filter,
                latencyMillis,
                "plugin-default-policy");
    }

    private String sourceId(DefaultPolicy policy) {
        String key = policy.policyKey() != null && !policy.policyKey().isBlank() ? policy.policyKey() : policy.title();
        String version = policy.version() != null && !policy.version().isBlank() ? policy.version() : "default";
        return key + "@" + version;
    }

    private String content(DefaultPolicy policy) {
        if (policy.examples() == null || policy.examples().isBlank()) {
            return nullToEmpty(policy.content());
        }
        return nullToEmpty(policy.content()) + "\nExamples:\n" + policy.examples();
    }

    private Map<String, Object> metadata(DefaultPolicy policy, double score) {
        Map<String, Object> metadata = new HashMap<>();
        put(metadata, "retriever", "plugin-default-policy");
        put(metadata, "policyKey", policy.policyKey());
        put(metadata, "version", policy.version());
        put(metadata, "category", policy.category());
        put(metadata, "severity", policy.severity());
        metadata.put("score", score);
        return metadata;
    }

    private double score(String query, DefaultPolicy policy) {
        if (query == null || query.isBlank()) {
            return 0.1d;
        }
        String haystack = String.join("\n",
                nullToEmpty(policy.policyKey()),
                nullToEmpty(policy.title()),
                nullToEmpty(policy.category()),
                nullToEmpty(policy.severity()),
                nullToEmpty(policy.content()),
                nullToEmpty(policy.examples()))
                .toLowerCase(Locale.ROOT);
        String[] tokens = query.toLowerCase(Locale.ROOT).split("[^\\p{IsHan}a-z0-9]+");
        double score = 0d;
        int count = 0;
        for (String token : tokens) {
            if (token.length() < 2) {
                continue;
            }
            count++;
            if (haystack.contains(token)) {
                score += 1d;
            }
        }
        return count == 0 ? 0.1d : Math.min(1d, score / count);
    }

    private void put(Map<String, Object> metadata, String key, Object value) {
        if (value != null) {
            metadata.put(key, value);
        }
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private record ScoredPolicy(DefaultPolicy policy, double score) {
    }
}
