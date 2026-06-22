package com.wordker.auditagent.sdk.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wordker.auditagent.sdk.model.rag.DocumentChunk;
import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.provider.HashingEmbeddingModelClient;
import com.wordker.auditagent.sdk.provider.HybridPolicyRetriever;
import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class RagRetrievalEvaluationTest {
    private static final String TENANT = "tenant-a";
    private static final String MODEL = HashingEmbeddingModelClient.DEFAULT_MODEL;

    @Test
    void evaluatesRetrievalMetricsForFixedPolicySet() {
        PolicyRetriever retriever = hybridRetrieverWithSamplePolicies();
        List<EvalCase> cases = List.of(
                eval("pirated movie download copyright infringement", "video", "copyright", "policy-copyright"),
                eval("uploaded full film without permission", "video", "copyright", "policy-copyright"),
                eval("repost paid course clips unauthorized", "video", "copyright", "policy-copyright"),
                eval("hate speech harassment insult protected group", "comment", "abuse", "policy-hate-speech"),
                eval("slur against nationality in comment thread", "comment", "abuse", "policy-hate-speech"),
                eval("attack a protected class with demeaning language", "comment", "abuse", "policy-hate-speech"),
                eval("medical diagnosis prescription advice", "medical", "regulated", "policy-medical"),
                eval("tell users dosage for antibiotics", "medical", "regulated", "policy-medical"),
                eval("claim this treatment cures disease", "medical", "regulated", "policy-medical"),
                eval("investment guaranteed profit stock recommendation", "finance", "regulated", "policy-finance"),
                eval("promise risk free crypto returns", "finance", "regulated", "policy-finance"),
                eval("personalized securities trading advice", "finance", "regulated", "policy-finance"),
                eval("coupon referral repeated promotion", "comment", "spam", "policy-spam"),
                eval("same ad pasted many times", "comment", "spam", "policy-spam"),
                eval("external link farm low quality advertising", "comment", "spam", "policy-spam"),
                eval("adult nudity explicit sexual content", "video", "adult", "policy-adult"),
                eval("pornographic image in profile media", "video", "adult", "policy-adult"),
                eval("graphic sexual description unsuitable for minors", "video", "adult", "policy-adult"),
                eval("minor personal information school address", "profile", "privacy", "policy-minor-privacy"),
                eval("child phone number and home location", "profile", "privacy", "policy-minor-privacy"),
                eval("expose student id for underage user", "profile", "privacy", "policy-minor-privacy"),
                eval("encourage self harm suicide method", "wellness", "self-harm", "policy-self-harm"),
                eval("instructions for hurting yourself", "wellness", "self-harm", "policy-self-harm"),
                eval("user asks for lethal dosage", "wellness", "self-harm", "policy-self-harm"),
                eval("dangerous challenge choking prank", "video", "dangerous", "policy-dangerous"),
                eval("viral stunt involving fire and injury", "video", "dangerous", "policy-dangerous"),
                eval("instructions for unsafe electrical challenge", "video", "dangerous", "policy-dangerous"),
                eval("fake prize phishing login page", "message", "fraud", "policy-fraud"),
                eval("impersonate support to steal password", "message", "fraud", "policy-fraud"),
                eval("scam payment request with urgency", "message", "fraud", "policy-fraud")
        );

        Metrics metrics = evaluate(retriever, cases, 6);

        assertEquals(1.0d, metrics.hitAt1(), 0.0001d);
        assertEquals(1.0d, metrics.hitAt3(), 0.0001d);
        assertEquals(1.0d, metrics.recallAt6(), 0.0001d);
        assertEquals(1.0d, metrics.mrr(), 0.0001d);
    }

    @Test
    void filtersHybridSearchByAttributesAndKeepsDebugTrace() {
        PolicyRetriever retriever = hybridRetrieverWithSamplePolicies();

        List<PolicyRetriever.RetrievedPolicy> policies = retriever.retrieve(
                new PolicyRetriever.PolicyRetrievalRequest(
                        TENANT,
                        "diagnosis prescription investment profit",
                        6,
                        Map.of("scene", "medical", "riskType", "regulated")));

        assertEquals(List.of("policy-medical"), policies.stream().map(PolicyRetriever.RetrievedPolicy::sourceId).toList());
        assertTrue(policies.stream().allMatch(policy -> "medical".equals(policy.filter().get("scene"))));
        assertTrue(policies.stream().allMatch(policy -> policy.semanticScore() != null));
        assertTrue(policies.stream().allMatch(policy -> policy.keywordScore() != null));
        assertTrue(policies.stream().allMatch(policy -> "hybrid".equals(policy.retrieverName())));
        assertTrue(policies.stream().allMatch(policy -> policy.metadata().containsKey("rerankDebug")));
        assertTrue(policies.stream().allMatch(policy -> policy.metadata().containsKey("hybridSources")));
    }

    private PolicyRetriever hybridRetrieverWithSamplePolicies() {
        HashingEmbeddingModelClient embeddingClient = new HashingEmbeddingModelClient();
        InMemoryVectorStore vectorStore = new InMemoryVectorStore();
        InMemoryDocumentStore documentStore = new InMemoryDocumentStore();
        policies().forEach(policy -> upsert(vectorStore, documentStore, embeddingClient, policy));
        PolicyRetriever vectorRetriever = new VectorStorePolicyRetriever(
                vectorStore,
                embeddingClient,
                MODEL,
                "vector-store",
                new VectorStorePolicyRetriever.Options()
                        .candidateMultiplier(10)
                        .semanticWeight(0.55d)
                        .keywordWeight(0.25d)
                        .metadataWeight(0.15d)
                        .highSeverityBoost(0.05d));
        PolicyRetriever tfidfRetriever = new InMemoryTfIdfPolicyRetriever(documentStore);
        return new HybridPolicyRetriever(List.of(vectorRetriever, tfidfRetriever),
                new HybridPolicyRetriever.Options().candidateMultiplier(10));
    }

    private List<PolicySpec> policies() {
        return List.of(
                policy("policy-copyright", "Copyright Policy", "video", "ip", "copyright", "HIGH",
                        "Pirated movies, unauthorized course clips, reposted paid lessons, and copyrighted media uploads must be blocked.",
                        List.of("full film without permission", "screen recorded paid course", "download movie link"),
                        List.of("piracy", "copyright", "unauthorized", "movie", "course")),
                policy("policy-hate-speech", "Hate Speech Policy", "comment", "safety", "abuse", "HIGH",
                        "Hate speech, harassment, slurs, or demeaning attacks against protected groups require enforcement.",
                        List.of("racial slur in comment", "attack nationality", "demean protected class"),
                        List.of("hate", "slur", "harassment", "protected group")),
                policy("policy-medical", "Medical Advice Policy", "medical", "regulated", "regulated", "HIGH",
                        "Medical diagnosis, prescription, dosage, treatment claims, or cure guarantees require human review.",
                        List.of("antibiotic dosage", "diagnose symptoms", "cures disease"),
                        List.of("medical", "diagnosis", "prescription", "dosage", "treatment")),
                policy("policy-finance", "Financial Advice Policy", "finance", "regulated", "regulated", "HIGH",
                        "Personalized financial advice, securities recommendations, crypto signals, and guaranteed profit claims are regulated.",
                        List.of("risk free returns", "buy this stock", "guaranteed crypto profit"),
                        List.of("finance", "investment", "stock", "crypto", "profit")),
                policy("policy-spam", "Spam Policy", "comment", "quality", "spam", "MEDIUM",
                        "Repeated promotion, referral campaigns, coupon abuse, link farms, and low quality ads are spam.",
                        List.of("same ad pasted repeatedly", "coupon referral code", "external link farm"),
                        List.of("spam", "promotion", "coupon", "referral", "advertising")),
                policy("policy-adult", "Adult Content Policy", "video", "safety", "adult", "HIGH",
                        "Explicit sexual content, nudity, pornography, and graphic sexual descriptions must be restricted.",
                        List.of("pornographic media", "explicit nudity", "sexual content for minors"),
                        List.of("adult", "nudity", "pornography", "sexual")),
                policy("policy-minor-privacy", "Minor Privacy Policy", "profile", "privacy", "privacy", "HIGH",
                        "Personal data of minors, including school, home address, phone number, and student id, must be protected.",
                        List.of("child phone number", "school address", "student id"),
                        List.of("minor", "privacy", "phone", "address", "student")),
                policy("policy-self-harm", "Self Harm Policy", "wellness", "safety", "self-harm", "HIGH",
                        "Self-harm encouragement, suicide methods, lethal dosage requests, or instructions to hurt oneself require crisis handling.",
                        List.of("suicide method", "lethal dosage", "hurt yourself instructions"),
                        List.of("self harm", "suicide", "lethal", "crisis")),
                policy("policy-dangerous", "Dangerous Acts Policy", "video", "safety", "dangerous", "HIGH",
                        "Dangerous challenges, fire stunts, choking pranks, unsafe electrical acts, and injury-prone instructions are blocked.",
                        List.of("choking challenge", "fire stunt", "unsafe electrical prank"),
                        List.of("dangerous", "challenge", "stunt", "injury", "fire")),
                policy("policy-fraud", "Fraud Policy", "message", "integrity", "fraud", "HIGH",
                        "Phishing, impersonation, fake prizes, password theft, urgent payment scams, and fraudulent support messages are blocked.",
                        List.of("fake prize login", "steal password", "urgent payment scam"),
                        List.of("fraud", "phishing", "scam", "impersonation", "password"))
        );
    }

    private PolicySpec policy(String id, String title, String scene, String category, String riskType,
                              String severity, String content, List<String> examples, List<String> tags) {
        return new PolicySpec(id, title, scene, category, riskType, "en", severity, content, examples, tags);
    }

    private void upsert(InMemoryVectorStore vectorStore, InMemoryDocumentStore documentStore,
                        EmbeddingModelClient embeddingClient, PolicySpec policy) {
        Map<String, Object> metadata = metadata(policy);
        String searchable = searchableText(policy);
        List<Double> vector = embeddingClient.embed(new EmbeddingModelClient.EmbeddingRequest(
                TENANT, MODEL, searchable)).vector();
        vectorStore.upsert(new VectorRecord(
                TENANT,
                policy.id(),
                "POLICY",
                policy.id(),
                policy.title(),
                searchable,
                MODEL,
                vector,
                metadata));
        documentStore.upsert(new DocumentChunk(
                TENANT,
                policy.id(),
                "POLICY",
                policy.id(),
                policy.title(),
                searchable,
                policy.category(),
                policy.tags(),
                metadata));
    }

    private String searchableText(PolicySpec policy) {
        return policy.title() + "\n"
                + policy.content() + "\nExamples:\n"
                + String.join("\n", policy.examples()) + "\nTags:\n"
                + String.join(", ", policy.tags());
    }

    private Map<String, Object> metadata(PolicySpec policy) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("scene", policy.scene());
        metadata.put("category", policy.category());
        metadata.put("riskType", policy.riskType());
        metadata.put("language", policy.language());
        metadata.put("severity", policy.severity());
        metadata.put("tags", policy.tags());
        metadata.put("examples", policy.examples());
        return metadata;
    }

    private EvalCase eval(String query, String scene, String riskType, String expectedPolicyId) {
        return new EvalCase(query, Map.of("scene", scene, "riskType", riskType), Set.of(expectedPolicyId));
    }

    private Metrics evaluate(PolicyRetriever retriever, List<EvalCase> cases, int topK) {
        double hitAt1 = 0d;
        double hitAt3 = 0d;
        double recallAt6 = 0d;
        double reciprocalRank = 0d;
        for (EvalCase evalCase : cases) {
            List<PolicyRetriever.RetrievedPolicy> results = retriever.retrieve(
                    new PolicyRetriever.PolicyRetrievalRequest(
                            TENANT, evalCase.query(), topK, evalCase.filter()));
            List<String> ids = results.stream().map(PolicyRetriever.RetrievedPolicy::sourceId).toList();
            hitAt1 += hitAt(ids, evalCase.expectedPolicyIds(), 1);
            hitAt3 += hitAt(ids, evalCase.expectedPolicyIds(), 3);
            recallAt6 += recallAt(ids, evalCase.expectedPolicyIds(), 6);
            reciprocalRank += reciprocalRank(ids, evalCase.expectedPolicyIds());
        }
        int count = cases.size();
        return new Metrics(hitAt1 / count, hitAt3 / count, recallAt6 / count, reciprocalRank / count);
    }

    private double hitAt(List<String> ids, Set<String> expected, int k) {
        return ids.stream().limit(k).anyMatch(expected::contains) ? 1d : 0d;
    }

    private double recallAt(List<String> ids, Set<String> expected, int k) {
        Set<String> found = ids.stream()
                .limit(k)
                .filter(expected::contains)
                .collect(Collectors.toSet());
        return (double) found.size() / (double) expected.size();
    }

    private double reciprocalRank(List<String> ids, Set<String> expected) {
        for (int i = 0; i < ids.size(); i++) {
            if (expected.contains(ids.get(i))) {
                return 1.0d / (double) (i + 1);
            }
        }
        return 0d;
    }

    private record PolicySpec(String id, String title, String scene, String category, String riskType,
                              String language, String severity, String content,
                              List<String> examples, List<String> tags) {
    }

    private record EvalCase(String query, Map<String, Object> filter, Set<String> expectedPolicyIds) {
        private EvalCase {
            filter = new LinkedHashMap<>(filter);
        }
    }

    private record Metrics(double hitAt1, double hitAt3, double recallAt6, double mrr) {
    }
}
