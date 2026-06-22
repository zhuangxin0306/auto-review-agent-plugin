package com.wordker.auditagent.sdk.agent.defaults;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.engine.content.PreparedAuditContent;
import com.wordker.auditagent.sdk.model.audit.AuditArtifact;
import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.media.TextSegment;
import com.wordker.auditagent.sdk.model.rag.RetrievalTrace;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import com.wordker.auditagent.sdk.prompt.DefaultPromptKeys;
import com.wordker.auditagent.sdk.prompt.PromptRenderer;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.AgentFailurePolicy;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import com.wordker.auditagent.sdk.spi.provider.ModelCallRequest;
import com.wordker.auditagent.sdk.spi.provider.ModelClient;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import com.wordker.auditagent.sdk.spi.store.PromptStore;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class DefaultCognitiveReasoningAgent implements SpecializedAgent {
    private final ObjectMapper objectMapper;
    private final ModelClient modelClient;
    private final PolicyRetriever policyRetriever;
    private final PromptStore promptStore;
    private final PromptRenderer promptRenderer;
    private final String defaultModel;
    private final int policyLimit;

    public DefaultCognitiveReasoningAgent(ModelClient modelClient, PolicyRetriever policyRetriever,
                                          PromptStore promptStore, String defaultModel) {
        this(modelClient, policyRetriever, promptStore, defaultModel, 6, new ObjectMapper(), new PromptRenderer());
    }

    public DefaultCognitiveReasoningAgent(ModelClient modelClient, PolicyRetriever policyRetriever,
                                          PromptStore promptStore, String defaultModel, int policyLimit,
                                          ObjectMapper objectMapper, PromptRenderer promptRenderer) {
        this.modelClient = modelClient;
        this.policyRetriever = policyRetriever;
        this.promptStore = promptStore;
        this.defaultModel = defaultModel != null && !defaultModel.isBlank() ? defaultModel : "deepseek-chat";
        this.policyLimit = policyLimit > 0 ? policyLimit : 6;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.promptRenderer = promptRenderer != null ? promptRenderer : new PromptRenderer();
    }

    @Override
    public String name() {
        return "CognitiveReasoningAgent";
    }

    @Override
    public int order() {
        return 90;
    }

    @Override
    public AgentFailurePolicy failurePolicy() {
        return AgentFailurePolicy.HUMAN_REVIEW;
    }

    @Override
    public boolean participatesInVote() {
        return true;
    }

    @Override
    public void process(AgentContext context) {
        try {
            context.retrievedPolicies().clear();
            List<PolicyRetriever.RetrievedPolicy> policies = retrievePolicies(context);
            context.retrievedPolicies().addAll(policies.stream()
                    .map(policy -> policy.title() + "\n" + policy.content())
                    .toList());
            recordRetrievalTrace(context, policies);
            if (modelClient == null) {
                conservativeResult(context, "model client is not configured");
                return;
            }
            DefaultPrompt promptTemplate = activePrompt(context);
            String prompt = promptRenderer.render(promptTemplate.content(), promptVariables(context));
            String model = promptTemplate.model() != null && !promptTemplate.model().isBlank()
                    ? promptTemplate.model()
                    : defaultModel;
            String response = modelClient.completeJson(new ModelCallRequest(
                    context.request().tenantId(), model, prompt, Map.of()));
            parseResult(response, context);
            context.result().getMetadata().put("cognitivePromptVersion", promptTemplate.version());
        } catch (Exception e) {
            conservativeResult(context, "reasoning failed; human review required: " + e.getMessage());
        }
    }

    private List<PolicyRetriever.RetrievedPolicy> retrievePolicies(AgentContext context) {
        if (policyRetriever == null) {
            return List.of();
        }
        String query = buildQuery(context);
        
        // Merge business context with agent metadata (like runId) for retrieval attributes
        Map<String, Object> attributes = new java.util.HashMap<>(context.request().businessContext());
        attributes.putAll(context.metadata());
        
        return policyRetriever.retrieve(new PolicyRetriever.PolicyRetrievalRequest(
                context.request().tenantId(), query, policyLimit, attributes));
    }

    private void recordRetrievalTrace(AgentContext context, List<PolicyRetriever.RetrievedPolicy> policies) {
        if (policies == null || policies.isEmpty()) {
            return;
        }
        PolicyRetriever.RetrievedPolicy first = policies.get(0);
        long latency = policies.stream()
                .mapToLong(PolicyRetriever.RetrievedPolicy::latencyMillis)
                .max()
                .orElse(0L);
        int candidateK = policies.stream()
                .mapToInt(PolicyRetriever.RetrievedPolicy::candidateK)
                .max()
                .orElse(policies.size());
        RetrievalTrace trace = new RetrievalTrace(
                first.query(),
                first.topK() > 0 ? first.topK() : policies.size(),
                candidateK,
                first.filter(),
                latency,
                retrieverNames(policies),
                policies);
        context.retrievalTraces().add(trace);
        context.result().getMetadata().put("retrievalTraces", context.retrievalTraces());
    }

    private String retrieverNames(List<PolicyRetriever.RetrievedPolicy> policies) {
        return policies.stream()
                .map(PolicyRetriever.RetrievedPolicy::retrieverName)
                .filter(Objects::nonNull)
                .filter(value -> !value.isBlank())
                .distinct()
                .collect(Collectors.joining(","));
    }

    private String buildQuery(AgentContext context) {
        PreparedAuditContent preparedContent = context.preparedContent();
        if (preparedContent != null && !preparedContent.retrievalQuery().isBlank()) {
            return preparedContent.retrievalQuery();
        }
        String text = context.request().textSegments().stream()
                .map(segment -> segment.text() != null ? segment.text() : "")
                .collect(Collectors.joining("\n"));
        String title = context.request().subject() != null ? context.request().subject().title() : "";
        String description = context.request().subject() != null ? context.request().subject().description() : "";
        return String.join("\n", List.of(title, description, text));
    }

    private DefaultPrompt activePrompt(AgentContext context) {
        if (promptStore == null) {
            return fallbackPrompt();
        }
        return promptStore.activePrompt(context.request().tenantId(), DefaultPromptKeys.COGNITIVE_PROMPT)
                .orElseGet(this::fallbackPrompt);
    }

    private Map<String, String> promptVariables(AgentContext context) throws Exception {
        return Map.of(
                "subjectJson", objectMapper.writeValueAsString(context.request().subject()),
                "textSegmentsJson", objectMapper.writeValueAsString(textSegmentsForPrompt(context)),
                "preparedContentJson", objectMapper.writeValueAsString(preparedContentView(context)),
                "moderationSignalsJson", objectMapper.writeValueAsString(context.moderationSignals()),
                "artifactsJson", objectMapper.writeValueAsString(context.result().getArtifacts()),
                "policiesText", String.join("\n", context.retrievedPolicies()));
    }

    private List<TextSegment> textSegmentsForPrompt(AgentContext context) {
        PreparedAuditContent preparedContent = context.preparedContent();
        if (preparedContent != null && !preparedContent.promptTextSegments().isEmpty()) {
            return preparedContent.promptTextSegments();
        }
        return context.request().textSegments();
    }

    private Map<String, Object> preparedContentView(AgentContext context) {
        PreparedAuditContent preparedContent = context.preparedContent();
        if (preparedContent == null) {
            return Map.of();
        }
        return Map.of(
                "condensed", preparedContent.condensed(),
                "originalSegmentCount", preparedContent.originalSegmentCount(),
                "originalCharCount", preparedContent.originalCharCount(),
                "chunkCount", preparedContent.chunks().size(),
                "sampledChunkIds", preparedContent.sampledChunks().stream().map(chunk -> chunk.id()).toList(),
                "promptCharCount", preparedContent.promptCharCount(),
                "summary", preparedContent.summary());
    }

    private DefaultPrompt fallbackPrompt() {
        return new DefaultPrompt(
                DefaultPromptKeys.COGNITIVE_PROMPT,
                "embedded-default",
                defaultModel,
                """
                        You are the final Review Judge Agent.
                        Make a review decision from evidence and policies. Do not map the result to a product-specific workflow status.

                        Subject:
                        {{subjectJson}}

                        Text segments:
                        {{textSegmentsJson}}

                        Prepared content metadata:
                        {{preparedContentJson}}

                        Specialist media signals:
                        {{moderationSignalsJson}}

                        Existing audit artifacts:
                        {{artifactsJson}}

                        Policies:
                        {{policiesText}}

                        Return JSON only:
                        {
                          "decision":"APPROVED|REJECTED|NEEDS_REVIEW",
                          "riskLevel":"LOW|MEDIUM|HIGH|UNKNOWN",
                          "recommendedAction":"ALLOW|BLOCK|HUMAN_REVIEW",
                          "score":80,
                          "confidence":0.8,
                          "reason":"short user-safe explanation",
                          "evidence":["..."],
                          "artifacts":[
                            {
                              "type":"POLICY_MATCH|RISK_EXPLANATION|REMEDIATION_HINT|DOMAIN_SIGNAL",
                              "name":"short artifact name",
                              "summary":"short audit-relevant summary",
                              "content":{},
                              "attributes":{"confidence":0.8}
                            }
                          ]
                        }
                        """,
                null);
    }

    private void parseResult(String json, AgentContext context) throws Exception {
        var content = objectMapper.readTree(extractPayload(json));
        context.result().setDecision(parseEnum(
                AuditDecision.class, content.path("decision").asText(), AuditDecision.NEEDS_REVIEW));
        context.result().setRiskLevel(parseEnum(
                RiskLevel.class, content.path("riskLevel").asText(), RiskLevel.UNKNOWN));
        context.result().setRecommendedAction(parseEnum(
                RecommendedAction.class, content.path("recommendedAction").asText(), RecommendedAction.HUMAN_REVIEW));
        context.result().setScore(content.path("score").isMissingNode() ? null : content.path("score").asInt());
        context.result().setConfidence(content.path("confidence").isMissingNode() ? null : content.path("confidence").asDouble());
        context.result().setReason(content.path("reason").asText());
        context.result().getEvidence().clear();
        for (var node : content.path("evidence")) {
            context.result().getEvidence().add(node.asText());
        }

        for (var node : content.path("artifacts")) {
            AuditArtifact artifact = new AuditArtifact();
            artifact.setType(node.path("type").asText("AUDIT_INSIGHT"));
            artifact.setSource(name());
            artifact.setName(node.path("name").asText());
            artifact.setSummary(node.path("summary").asText());
            artifact.setContent(objectMapper.convertValue(node.path("content"), Object.class));
            artifact.getAttributes().putAll(objectMapper.convertValue(
                    node.path("attributes"),
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Object.class)));
            context.result().getArtifacts().add(artifact);
        }
    }

    private void conservativeResult(AgentContext context, String reason) {
        context.result().setDecision(AuditDecision.NEEDS_REVIEW);
        context.result().setRiskLevel(RiskLevel.UNKNOWN);
        context.result().setRecommendedAction(RecommendedAction.HUMAN_REVIEW);
        context.result().setReason(reason);
    }

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        try {
            return Enum.valueOf(type, value);
        } catch (Exception e) {
            return fallback;
        }
    }

    private String extractPayload(String json) throws Exception {
        var root = objectMapper.readTree(json);
        return root.has("choices")
                ? root.path("choices").path(0).path("message").path("content").asText()
                : json;
    }
}
