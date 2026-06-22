package com.wordker.auditagent.sdk.engine.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.agent.defaults.DefaultCognitiveReasoningAgent;
import com.wordker.auditagent.sdk.agent.defaults.DefaultContentAnalysisAgent;
import com.wordker.auditagent.sdk.agent.defaults.DefaultMediaSignalAgent;
import com.wordker.auditagent.sdk.provider.CompositeModerationTool;
import com.wordker.auditagent.sdk.provider.CompositePolicyRetriever;
import com.wordker.auditagent.sdk.provider.HashingEmbeddingModelClient;
import com.wordker.auditagent.sdk.provider.NoopModerationTool;
import com.wordker.auditagent.sdk.provider.OpenAiCompatibleModelClient;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.provider.ModelClient;
import com.wordker.auditagent.sdk.spi.provider.ModerationTool;
import com.wordker.auditagent.sdk.spi.skill.AgentSkill;
import com.wordker.auditagent.sdk.spi.skill.SkillExecutor;
import com.wordker.auditagent.sdk.spi.skill.SkillRegistry;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import com.wordker.auditagent.sdk.spi.store.PromptStore;
import com.wordker.auditagent.sdk.spi.store.TraceStore;
import com.wordker.auditagent.sdk.store.CompositePromptStore;
import com.wordker.auditagent.sdk.store.NoopPolicyRetriever;
import com.wordker.auditagent.sdk.store.PluginPolicyRetriever;
import com.wordker.auditagent.sdk.store.PluginPromptStore;
import java.util.ArrayList;
import java.util.List;

public class ReviewAgentRuntimeBuilder {
    private final List<ReviewAgentPlugin> plugins = new ArrayList<>();
    private final List<SpecializedAgent> agents = new ArrayList<>();
    private final List<AgentSkill> skills = new ArrayList<>();
    private final List<ModerationTool> moderationTools = new ArrayList<>();
    private final List<PolicyRetriever> policyRetrievers = new ArrayList<>();
    private final List<PromptStore> promptStores = new ArrayList<>();
    private ObjectMapper objectMapper = new ObjectMapper();
    private ModelClient modelClient;
    private EmbeddingModelClient embeddingModelClient = new HashingEmbeddingModelClient();
    private TraceStore traceStore;
    private ReviewEngineOptions options = new ReviewEngineOptions();
    private OpenAiCompatibleModelClient.Options modelOptions = new OpenAiCompatibleModelClient.Options();
    private String defaultModel = "deepseek-chat";
    private int policyLimit = 6;
    private boolean serviceLoaderEnabled = true;
    private boolean mediaSignalAgentEnabled = true;
    private boolean contentAnalysisAgentEnabled = true;
    private boolean cognitiveReasoningAgentEnabled = true;

    public ReviewAgentRuntimeBuilder objectMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        return this;
    }

    public ReviewAgentRuntimeBuilder modelClient(ModelClient modelClient) {
        this.modelClient = modelClient;
        return this;
    }

    public ReviewAgentRuntimeBuilder modelOptions(OpenAiCompatibleModelClient.Options modelOptions) {
        this.modelOptions = modelOptions != null ? modelOptions : new OpenAiCompatibleModelClient.Options();
        return this;
    }

    public ReviewAgentRuntimeBuilder embeddingModelClient(EmbeddingModelClient embeddingModelClient) {
        this.embeddingModelClient = embeddingModelClient;
        return this;
    }

    public ReviewAgentRuntimeBuilder traceStore(TraceStore traceStore) {
        this.traceStore = traceStore;
        return this;
    }

    public ReviewAgentRuntimeBuilder options(ReviewEngineOptions options) {
        this.options = options != null ? options : new ReviewEngineOptions();
        return this;
    }

    public ReviewAgentRuntimeBuilder defaultModel(String defaultModel) {
        if (defaultModel != null && !defaultModel.isBlank()) {
            this.defaultModel = defaultModel;
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder policyLimit(int policyLimit) {
        if (policyLimit > 0) {
            this.policyLimit = policyLimit;
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder serviceLoaderEnabled(boolean serviceLoaderEnabled) {
        this.serviceLoaderEnabled = serviceLoaderEnabled;
        return this;
    }

    public ReviewAgentRuntimeBuilder mediaSignalAgentEnabled(boolean mediaSignalAgentEnabled) {
        this.mediaSignalAgentEnabled = mediaSignalAgentEnabled;
        return this;
    }

    public ReviewAgentRuntimeBuilder contentAnalysisAgentEnabled(boolean contentAnalysisAgentEnabled) {
        this.contentAnalysisAgentEnabled = contentAnalysisAgentEnabled;
        return this;
    }

    public ReviewAgentRuntimeBuilder cognitiveReasoningAgentEnabled(boolean cognitiveReasoningAgentEnabled) {
        this.cognitiveReasoningAgentEnabled = cognitiveReasoningAgentEnabled;
        return this;
    }

    public ReviewAgentRuntimeBuilder plugin(ReviewAgentPlugin plugin) {
        if (plugin != null) {
            this.plugins.add(plugin);
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder plugins(List<ReviewAgentPlugin> plugins) {
        if (plugins != null) {
            plugins.forEach(this::plugin);
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder agent(SpecializedAgent agent) {
        if (agent != null) {
            this.agents.add(agent);
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder skill(AgentSkill skill) {
        if (skill != null) {
            this.skills.add(skill);
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder moderationTool(ModerationTool moderationTool) {
        if (moderationTool != null) {
            this.moderationTools.add(moderationTool);
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder policyRetriever(PolicyRetriever policyRetriever) {
        if (policyRetriever != null) {
            this.policyRetrievers.add(policyRetriever);
        }
        return this;
    }

    public ReviewAgentRuntimeBuilder promptStore(PromptStore promptStore) {
        if (promptStore != null) {
            this.promptStores.add(promptStore);
        }
        return this;
    }

    public DefaultReviewAgentEngine build() {
        PluginRegistry pluginRegistry = pluginRegistry();
        ModelClient activeModelClient = modelClient != null
                ? modelClient
                : new OpenAiCompatibleModelClient(modelOptions, objectMapper);
        PolicyRetriever activePolicyRetriever = policyRetriever(pluginRegistry);
        PromptStore activePromptStore = promptStore(pluginRegistry);
        ModerationTool activeModerationTool = moderationTool(pluginRegistry);

        List<SpecializedAgent> runtimeAgents = new ArrayList<>();
        if (mediaSignalAgentEnabled) {
            runtimeAgents.add(new DefaultMediaSignalAgent(activeModerationTool));
        }
        if (contentAnalysisAgentEnabled) {
            runtimeAgents.add(new DefaultContentAnalysisAgent(
                    activeModelClient,
                    activePromptStore,
                    defaultModel,
                    objectMapper,
                    null));
        }
        if (cognitiveReasoningAgentEnabled) {
            runtimeAgents.add(new DefaultCognitiveReasoningAgent(
                    activeModelClient,
                    activePolicyRetriever,
                    activePromptStore,
                    defaultModel,
                    policyLimit,
                    objectMapper,
                    null));
        }
        runtimeAgents.addAll(pluginRegistry.agents());
        runtimeAgents.addAll(agents);

        List<AgentSkill> runtimeSkills = new ArrayList<>(pluginRegistry.skills());
        runtimeSkills.addAll(skills);
        SkillExecutor skillExecutor = runtimeSkills.isEmpty()
                ? SkillExecutor.empty()
                : new SkillExecutor(new SkillRegistry(runtimeSkills));

        return new DefaultReviewAgentEngine(
                runtimeAgents,
                traceStore,
                options,
                new DefaultAgentPlanner(),
                new MajorityVoteAggregator(),
                new DefaultAuditResultValidator(),
                new ConservativeResultReviewer(),
                skillExecutor);
    }

    public EmbeddingModelClient embeddingModelClient() {
        return embeddingModelClient;
    }

    private PluginRegistry pluginRegistry() {
        List<ReviewAgentPlugin> runtimePlugins = new ArrayList<>(plugins);
        if (serviceLoaderEnabled) {
            runtimePlugins.addAll(PluginRegistry.loadFromServiceLoader().plugins());
        }
        return new PluginRegistry(runtimePlugins);
    }

    private PolicyRetriever policyRetriever(PluginRegistry pluginRegistry) {
        List<PolicyRetriever> retrievers = new ArrayList<>(policyRetrievers);
        if (!pluginRegistry.defaultPolicies().isEmpty()) {
            retrievers.add(new PluginPolicyRetriever(pluginRegistry.defaultPolicies()));
        }
        if (retrievers.isEmpty()) {
            return new NoopPolicyRetriever();
        }
        return retrievers.size() == 1 ? retrievers.get(0) : new CompositePolicyRetriever(retrievers);
    }

    private PromptStore promptStore(PluginRegistry pluginRegistry) {
        List<PromptStore> stores = new ArrayList<>(promptStores);
        if (!pluginRegistry.defaultPrompts().isEmpty()) {
            stores.add(new PluginPromptStore(pluginRegistry.defaultPrompts()));
        }
        return stores.size() == 1 ? stores.get(0) : new CompositePromptStore(stores);
    }

    private ModerationTool moderationTool(PluginRegistry pluginRegistry) {
        List<ModerationTool> tools = new ArrayList<>(moderationTools);
        tools.addAll(pluginRegistry.tools());
        if (tools.isEmpty()) {
            return new NoopModerationTool();
        }
        return tools.size() == 1 ? tools.get(0) : new CompositeModerationTool(tools);
    }
}
