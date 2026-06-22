package com.wordker.auditagent.sdk.agent.defaults;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.engine.content.PreparedAuditContent;
import com.wordker.auditagent.sdk.model.audit.AuditArtifact;
import com.wordker.auditagent.sdk.model.media.TextSegment;
import com.wordker.auditagent.sdk.prompt.DefaultPromptKeys;
import com.wordker.auditagent.sdk.prompt.PromptRenderer;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.AgentFailurePolicy;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import com.wordker.auditagent.sdk.spi.provider.ModelCallRequest;
import com.wordker.auditagent.sdk.spi.provider.ModelClient;
import com.wordker.auditagent.sdk.spi.store.PromptStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DefaultContentAnalysisAgent implements SpecializedAgent {
    private final ObjectMapper objectMapper;
    private final ModelClient modelClient;
    private final PromptStore promptStore;
    private final PromptRenderer promptRenderer;
    private final String defaultModel;

    public DefaultContentAnalysisAgent(ModelClient modelClient, PromptStore promptStore, String defaultModel) {
        this(modelClient, promptStore, defaultModel, new ObjectMapper(), new PromptRenderer());
    }

    public DefaultContentAnalysisAgent(ModelClient modelClient, PromptStore promptStore, String defaultModel,
                                       ObjectMapper objectMapper, PromptRenderer promptRenderer) {
        this.modelClient = modelClient;
        this.promptStore = promptStore;
        this.defaultModel = defaultModel != null && !defaultModel.isBlank() ? defaultModel : "deepseek-chat";
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.promptRenderer = promptRenderer != null ? promptRenderer : new PromptRenderer();
    }

    @Override
    public String name() {
        return "ContentAnalysisAgent";
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public boolean supports(AgentContext context) {
        return !textSegmentsForPrompt(context).isEmpty();
    }

    @Override
    public AgentFailurePolicy failurePolicy() {
        return AgentFailurePolicy.CONTINUE;
    }

    @Override
    public void process(AgentContext context) {
        if (modelClient == null || textSegmentsForPrompt(context).isEmpty()) {
            return;
        }
        try {
            DefaultPrompt promptTemplate = activePrompt(context);
            String prompt = promptRenderer.render(promptTemplate.content(), promptVariables(context));
            String model = promptTemplate.model() != null && !promptTemplate.model().isBlank()
                    ? promptTemplate.model()
                    : defaultModel;
            String response = modelClient.completeJson(new ModelCallRequest(
                    context.request().tenantId(), model, prompt, Map.of()));
            context.result().getArtifacts().getItems().addAll(parseArtifacts(response));
            context.result().getMetadata().put("contentAnalysisPromptVersion", promptTemplate.version());
        } catch (Exception e) {
            context.metadata().put("contentAnalysisError", e.getMessage());
        }
    }

    @SuppressWarnings("deprecation")
    private DefaultPrompt activePrompt(AgentContext context) {
        if (promptStore == null) {
            return fallbackPrompt();
        }
        return promptStore.activePrompt(context.request().tenantId(), DefaultPromptKeys.CONTENT_ANALYSIS_PROMPT)
                .or(() -> promptStore.activePrompt(context.request().tenantId(), DefaultPromptKeys.LINGUISTICS_PROMPT))
                .orElseGet(this::fallbackPrompt);
    }

    private Map<String, String> promptVariables(AgentContext context) throws Exception {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("subjectJson", objectMapper.writeValueAsString(context.request().subject()));
        variables.put("textSegmentsJson", objectMapper.writeValueAsString(textSegmentsForPrompt(context)));
        variables.put("preparedContentJson", objectMapper.writeValueAsString(preparedContentView(context)));
        variables.put("contentLocale", context.request().contentLocale());
        variables.put("outputLocale", context.request().outputLocale());
        variables.put("businessContextJson", objectMapper.writeValueAsString(context.request().businessContext()));
        return variables;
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
                DefaultPromptKeys.CONTENT_ANALYSIS_PROMPT,
                "embedded-default",
                defaultModel,
                """
                        You are a reusable content analysis agent in a general audit pipeline.
                        Extract audit-relevant observations from the submitted content. Do not make the final decision.

                        Subject:
                        {{subjectJson}}

                        Content locale: {{contentLocale}}
                        Preferred output locale: {{outputLocale}}

                        Text segments:
                        {{textSegmentsJson}}

                        Prepared content metadata:
                        {{preparedContentJson}}

                        Business context:
                        {{businessContextJson}}

                        Return JSON only:
                        {
                          "artifacts":[
                            {
                              "type":"CONTENT_OBSERVATION|NORMALIZED_TEXT|ENTITY|CLAIM|LANGUAGE_SIGNAL|DOMAIN_SIGNAL",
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

    private List<AuditArtifact> parseArtifacts(String json) {
        try {
            var content = objectMapper.readTree(extractPayload(json));
            List<AuditArtifact> results = new ArrayList<>();
            for (var node : content.path("artifacts")) {
                AuditArtifact artifact = new AuditArtifact();
                artifact.setType(node.path("type").asText("CONTENT_OBSERVATION"));
                artifact.setSource(name());
                artifact.setName(node.path("name").asText());
                artifact.setSummary(node.path("summary").asText());
                artifact.setContent(objectMapper.convertValue(node.path("content"), Object.class));
                artifact.getAttributes().putAll(objectMapper.convertValue(
                        node.path("attributes"),
                        objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Object.class)));
                results.add(artifact);
            }
            return results;
        } catch (Exception e) {
            return List.of();
        }
    }

    private String extractPayload(String json) throws Exception {
        var root = objectMapper.readTree(json);
        return root.has("choices")
                ? root.path("choices").path(0).path("message").path("content").asText()
                : json;
    }
}
