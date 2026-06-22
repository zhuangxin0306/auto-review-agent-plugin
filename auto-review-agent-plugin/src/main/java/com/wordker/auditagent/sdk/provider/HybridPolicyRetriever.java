package com.wordker.auditagent.sdk.provider;

import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HybridPolicyRetriever implements PolicyRetriever {
    private final List<PolicyRetriever> retrievers;
    private final Options options;

    public HybridPolicyRetriever(List<PolicyRetriever> retrievers) {
        this(retrievers, new Options());
    }

    public HybridPolicyRetriever(List<PolicyRetriever> retrievers, Options options) {
        this.retrievers = retrievers != null
                ? retrievers.stream().filter(retriever -> retriever != null && retriever != this).toList()
                : List.of();
        this.options = options != null ? options : new Options();
    }

    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        if (retrievers.isEmpty()) {
            return List.of();
        }
        long start = System.currentTimeMillis();
        int topK = Math.max(1, request.limit());
        int candidateK = Math.max(topK * options.candidateMultiplier(), options.minCandidateK());
        Map<String, Candidate> merged = new LinkedHashMap<>();
        for (PolicyRetriever retriever : retrievers) {
            List<RetrievedPolicy> policies = retrieveCandidates(retriever, request, candidateK);
            for (RetrievedPolicy policy : policies) {
                if (policy == null) {
                    continue;
                }
                merged.merge(key(policy), new Candidate(policy), Candidate::merge);
            }
        }
        long latencyMillis = System.currentTimeMillis() - start;
        return merged.values().stream()
                .map(candidate -> rerank(candidate, request, topK, candidateK, latencyMillis))
                .sorted(Comparator.comparingDouble(RetrievedPolicy::score).reversed())
                .limit(topK)
                .toList();
    }

    private List<RetrievedPolicy> retrieveCandidates(PolicyRetriever retriever,
                                                     PolicyRetrievalRequest request,
                                                     int candidateK) {
        try {
            List<RetrievedPolicy> policies = retriever.retrieve(new PolicyRetrievalRequest(
                    request.tenantId(), request.query(), candidateK, request.attributes()));
            return policies != null ? policies : List.of();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private RetrievedPolicy rerank(Candidate candidate, PolicyRetrievalRequest request,
                                   int topK, int candidateK, long latencyMillis) {
        RetrievedPolicy best = candidate.best();
        double sourceScore = normalize(best.score());
        double semantic = best.semanticScore() != null ? normalize(best.semanticScore()) : 0d;
        double keyword = best.keywordScore() != null ? normalize(best.keywordScore()) : 0d;
        double metadataMatch = metadataMatchScore(request.attributes(), best);
        double routeBoost = Math.min(options.routeBoostCap(), Math.max(0, candidate.sources().size() - 1) * options.routeBoost());
        double severityBoost = "HIGH".equalsIgnoreCase(stringValue(best.metadata().get("severity")))
                ? options.highSeverityBoost()
                : 0d;
        double finalScore = sourceScore * options.sourceScoreWeight()
                + semantic * options.semanticWeight()
                + keyword * options.keywordWeight()
                + metadataMatch * options.metadataWeight()
                + routeBoost
                + severityBoost;

        Map<String, Object> metadata = new HashMap<>(best.metadata());
        metadata.put("score", finalScore);
        metadata.put("hybridSourceScore", sourceScore);
        metadata.put("hybridMetadataMatchScore", metadataMatch);
        metadata.put("hybridRouteBoost", routeBoost);
        metadata.put("hybridSources", candidate.sources());
        metadata.put("rerankDebug", Map.of(
                "retriever", "hybrid",
                "candidateK", candidateK,
                "sourceScoreWeight", options.sourceScoreWeight(),
                "semanticWeight", options.semanticWeight(),
                "keywordWeight", options.keywordWeight(),
                "metadataWeight", options.metadataWeight(),
                "routeBoost", routeBoost,
                "severityBoost", severityBoost,
                "sourceScores", candidate.sourceScores()));

        return new RetrievedPolicy(
                best.sourceType(),
                best.sourceId(),
                best.title(),
                best.content(),
                finalScore,
                metadata,
                request.query(),
                topK,
                candidateK,
                semantic,
                keyword,
                request.attributes(),
                latencyMillis,
                "hybrid");
    }

    private double metadataMatchScore(Map<String, Object> filter, RetrievedPolicy policy) {
        if (filter == null || filter.isEmpty()) {
            return 0d;
        }
        int expected = 0;
        int matched = 0;
        for (String key : List.of("scene", "category", "riskType", "language", "severity", "sourceType")) {
            Object value = filter.get(key);
            if (value == null || String.valueOf(value).isBlank()) {
                continue;
            }
            expected++;
            String actual = "sourceType".equals(key) ? policy.sourceType() : stringValue(policy.metadata().get(key));
            if (String.valueOf(value).equalsIgnoreCase(actual != null ? actual : "")) {
                matched++;
            }
        }
        return expected == 0 ? 0d : (double) matched / (double) expected;
    }

    private double normalize(double value) {
        return Math.max(0d, Math.min(1d, value));
    }

    private String key(RetrievedPolicy policy) {
        return nullToEmpty(policy.sourceType()) + ":" + nullToEmpty(policy.sourceId());
    }

    private String stringValue(Object value) {
        return value != null ? String.valueOf(value) : "";
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private static final class Candidate {
        private RetrievedPolicy best;
        private final List<String> sources = new ArrayList<>();
        private final Map<String, Double> sourceScores = new LinkedHashMap<>();

        private Candidate(RetrievedPolicy policy) {
            this.best = policy;
            add(policy);
        }

        private Candidate merge(Candidate other) {
            other.sources.forEach(source -> {
                if (!sources.contains(source)) {
                    sources.add(source);
                }
            });
            sourceScores.putAll(other.sourceScores);
            if (other.best.score() > best.score()) {
                best = other.best;
            }
            return this;
        }

        private void add(RetrievedPolicy policy) {
            String source = policy.retrieverName() != null && !policy.retrieverName().isBlank()
                    ? policy.retrieverName()
                    : stringValue(policy.metadata().get("retriever"));
            if (source.isBlank()) {
                source = "unknown";
            }
            sources.add(source);
            sourceScores.put(source, policy.score());
        }

        private RetrievedPolicy best() {
            return best;
        }

        private List<String> sources() {
            return List.copyOf(sources);
        }

        private Map<String, Double> sourceScores() {
            return Map.copyOf(sourceScores);
        }

        private String stringValue(Object value) {
            return value != null ? String.valueOf(value) : "";
        }
    }

    public static class Options {
        private int candidateMultiplier = 10;
        private int minCandidateK = 30;
        private double sourceScoreWeight = 0.45d;
        private double semanticWeight = 0.25d;
        private double keywordWeight = 0.15d;
        private double metadataWeight = 0.10d;
        private double routeBoost = 0.03d;
        private double routeBoostCap = 0.09d;
        private double highSeverityBoost = 0.03d;

        public int candidateMultiplier() {
            return candidateMultiplier;
        }

        public Options candidateMultiplier(int candidateMultiplier) {
            this.candidateMultiplier = Math.max(1, candidateMultiplier);
            return this;
        }

        public int minCandidateK() {
            return minCandidateK;
        }

        public Options minCandidateK(int minCandidateK) {
            this.minCandidateK = Math.max(1, minCandidateK);
            return this;
        }

        public double sourceScoreWeight() {
            return sourceScoreWeight;
        }

        public Options sourceScoreWeight(double sourceScoreWeight) {
            this.sourceScoreWeight = Math.max(0d, sourceScoreWeight);
            return this;
        }

        public double semanticWeight() {
            return semanticWeight;
        }

        public Options semanticWeight(double semanticWeight) {
            this.semanticWeight = Math.max(0d, semanticWeight);
            return this;
        }

        public double keywordWeight() {
            return keywordWeight;
        }

        public Options keywordWeight(double keywordWeight) {
            this.keywordWeight = Math.max(0d, keywordWeight);
            return this;
        }

        public double metadataWeight() {
            return metadataWeight;
        }

        public Options metadataWeight(double metadataWeight) {
            this.metadataWeight = Math.max(0d, metadataWeight);
            return this;
        }

        public double routeBoost() {
            return routeBoost;
        }

        public Options routeBoost(double routeBoost) {
            this.routeBoost = Math.max(0d, routeBoost);
            return this;
        }

        public double routeBoostCap() {
            return routeBoostCap;
        }

        public Options routeBoostCap(double routeBoostCap) {
            this.routeBoostCap = Math.max(0d, routeBoostCap);
            return this;
        }

        public double highSeverityBoost() {
            return highSeverityBoost;
        }

        public Options highSeverityBoost(double highSeverityBoost) {
            this.highSeverityBoost = Math.max(0d, highSeverityBoost);
            return this;
        }
    }
}
