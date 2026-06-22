package com.wordker.auditagent.starter.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.agent.defaults.DefaultCognitiveReasoningAgent;
import com.wordker.auditagent.sdk.agent.defaults.DefaultContentAnalysisAgent;
import com.wordker.auditagent.sdk.agent.defaults.DefaultMediaSignalAgent;
import com.wordker.auditagent.sdk.engine.runtime.AgentPlanner;
import com.wordker.auditagent.sdk.engine.runtime.AgentVoteAggregator;
import com.wordker.auditagent.sdk.engine.runtime.AgentRegistry;
import com.wordker.auditagent.sdk.engine.runtime.AuditResultValidator;
import com.wordker.auditagent.sdk.engine.runtime.ConservativeResultReviewer;
import com.wordker.auditagent.sdk.engine.runtime.DefaultReviewAgentEngine;
import com.wordker.auditagent.sdk.engine.runtime.DefaultAgentPlanner;
import com.wordker.auditagent.sdk.engine.runtime.DefaultAuditResultValidator;
import com.wordker.auditagent.sdk.engine.runtime.MajorityVoteAggregator;
import com.wordker.auditagent.sdk.engine.runtime.PluginRegistry;
import com.wordker.auditagent.sdk.engine.runtime.ResultReviewer;
import com.wordker.auditagent.sdk.engine.runtime.ReviewEngineOptions;
import com.wordker.auditagent.sdk.provider.CompositeModerationTool;
import com.wordker.auditagent.sdk.provider.CompositePolicyRetriever;
import com.wordker.auditagent.sdk.provider.NoopModerationTool;
import com.wordker.auditagent.sdk.provider.HashingEmbeddingModelClient;
import com.wordker.auditagent.sdk.provider.OpenAiCompatibleModelClient;
import com.wordker.auditagent.sdk.provider.OpenAiCompatibleEmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.engine.AgentFailurePolicy;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;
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
import com.wordker.auditagent.sdk.store.NoopPolicyRetriever;
import com.wordker.auditagent.sdk.store.PluginPolicyRetriever;
import com.wordker.auditagent.sdk.store.CompositePromptStore;
import com.wordker.auditagent.sdk.store.PluginPromptStore;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@AutoConfiguration
@ConditionalOnClass(ReviewAgentEngine.class)
@EnableConfigurationProperties(AutoReviewAgentProperties.class)
@ConditionalOnProperty(prefix = "auto-review-agent", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReviewAgentEngineAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    public PluginRegistry autoReviewAgentPluginRegistry(AutoReviewAgentProperties properties) {
        if (!properties.getPlugins().isServiceLoaderEnabled()) {
            return new PluginRegistry(List.of());
        }
        return PluginRegistry.loadFromServiceLoader();
    }

    @Bean
    @ConditionalOnMissingBean
    public ModelClient autoReviewAgentModelClient(AutoReviewAgentProperties properties,
                                                  ObjectProvider<ObjectMapper> objectMapperProvider) {
        AutoReviewAgentProperties.Model model = properties.getModel();
        OpenAiCompatibleModelClient.Options options = new OpenAiCompatibleModelClient.Options()
                .apiKey(model.getApiKey())
                .baseUrl(model.getBaseUrl())
                .timeoutSeconds(model.getTimeoutSeconds())
                .maxRequestsPerMinute(model.getMaxRequestsPerMinute())
                .maxEstimatedTokensPerMinute(model.getMaxEstimatedTokensPerMinute())
                .fallbackApiKey(model.getFallbackApiKey())
                .fallbackBaseUrl(model.getFallbackBaseUrl())
                .fallbackModel(model.getFallbackModel());
        return new OpenAiCompatibleModelClient(options, objectMapperProvider.getIfAvailable(ObjectMapper::new));
    }

    @Bean
    @ConditionalOnMissingBean
    public TraceStore autoReviewAgentTraceStore() {
        return new TraceStore() {};
    }

    @Bean
    @Primary
    @ConditionalOnMissingBean(name = "autoReviewAgentPolicyRetriever")
    public PolicyRetriever autoReviewAgentPolicyRetriever(PluginRegistry pluginRegistry,
                                                          ListableBeanFactory beanFactory) {
        List<PolicyRetriever> retrievers = beansOfType(
                beanFactory,
                PolicyRetriever.class,
                "autoReviewAgentPolicyRetriever",
                CompositePolicyRetriever.class);
        if (!pluginRegistry.defaultPolicies().isEmpty()) {
            retrievers.add(new PluginPolicyRetriever(pluginRegistry.defaultPolicies()));
        }
        if (retrievers.isEmpty()) {
            return new NoopPolicyRetriever();
        }
        return retrievers.size() == 1 ? retrievers.get(0) : new CompositePolicyRetriever(retrievers);
    }

    @Bean
    @Primary
    @ConditionalOnMissingBean(name = "autoReviewAgentPromptStore")
    public PromptStore autoReviewAgentPromptStore(PluginRegistry pluginRegistry,
                                                  ListableBeanFactory beanFactory) {
        List<PromptStore> stores = beansOfType(
                beanFactory,
                PromptStore.class,
                "autoReviewAgentPromptStore",
                CompositePromptStore.class);
        if (!pluginRegistry.defaultPrompts().isEmpty()) {
            stores.add(new PluginPromptStore(pluginRegistry.defaultPrompts()));
        }
        return stores.size() == 1 ? stores.get(0) : new CompositePromptStore(stores);
    }

    @Bean
    @ConditionalOnMissingBean
    public EmbeddingModelClient autoReviewAgentEmbeddingModelClient(AutoReviewAgentProperties properties,
                                                                    ObjectProvider<ObjectMapper> objectMapperProvider) {
        AutoReviewAgentProperties.Embedding embedding = properties.getEmbedding();
        boolean openAiCompatible = "openai-compatible".equalsIgnoreCase(embedding.getProvider())
                || (embedding.getApiKey() != null && !embedding.getApiKey().isBlank());
        if (openAiCompatible) {
            OpenAiCompatibleEmbeddingModelClient.Options options =
                    new OpenAiCompatibleEmbeddingModelClient.Options()
                            .apiKey(embedding.getApiKey())
                            .baseUrl(embedding.getBaseUrl())
                            .model(embedding.getModel())
                            .timeoutSeconds(embedding.getTimeoutSeconds());
            return new OpenAiCompatibleEmbeddingModelClient(
                    options,
                    objectMapperProvider.getIfAvailable(ObjectMapper::new));
        }
        return new HashingEmbeddingModelClient();
    }

    @Bean
    @Primary
    @ConditionalOnMissingBean(name = "autoReviewAgentModerationTool")
    public ModerationTool autoReviewAgentModerationTool(PluginRegistry pluginRegistry,
                                                        ListableBeanFactory beanFactory) {
        List<ModerationTool> tools = beansOfType(
                beanFactory,
                ModerationTool.class,
                "autoReviewAgentModerationTool",
                CompositeModerationTool.class);
        tools.addAll(pluginRegistry.tools());
        if (tools.isEmpty()) {
            return new NoopModerationTool();
        }
        return tools.size() == 1 ? tools.get(0) : new CompositeModerationTool(tools);
    }

    @Bean
    @ConditionalOnMissingBean
    public SkillRegistry autoReviewAgentSkillRegistry(PluginRegistry pluginRegistry,
                                                      ObjectProvider<AgentSkill> springSkills) {
        List<AgentSkill> skills = new ArrayList<>(pluginRegistry.skills());
        springSkills.stream().forEach(skills::add);
        return new SkillRegistry(skills);
    }

    @Bean
    @ConditionalOnMissingBean
    public SkillExecutor autoReviewAgentSkillExecutor(SkillRegistry skillRegistry) {
        return new SkillExecutor(skillRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public AgentRegistry autoReviewAgentAgentRegistry(PluginRegistry pluginRegistry,
                                                      ObjectProvider<SpecializedAgent> springAgents) {
        return AgentRegistry.merge(springAgents.stream().toList(), pluginRegistry.agents());
    }

    @Bean
    @ConditionalOnMissingBean
    public ReviewEngineOptions autoReviewAgentEngineOptions(AutoReviewAgentProperties properties) {
        AutoReviewAgentProperties.Engine engine = properties.getEngine();
        AutoReviewAgentProperties.LongContent longContent = properties.getLongContent();
        ReviewEngineOptions options = new ReviewEngineOptions()
                .conditionalRoutingEnabled(engine.isConditionalRoutingEnabled())
                .parallelExecutionEnabled(engine.isParallelExecutionEnabled())
                .votingEnabled(engine.isVotingEnabled())
                .reflectionEnabled(engine.isReflectionEnabled())
                .schemaValidationEnabled(engine.isSchemaValidationEnabled())
                .parallelism(engine.getParallelism())
                .minimumConfidenceForAutoDecision(engine.getMinimumConfidenceForAutoDecision())
                .longContentProcessingEnabled(longContent.isEnabled())
                .longContentMaxPromptChars(longContent.getMaxPromptChars())
                .longContentChunkSizeChars(longContent.getChunkSizeChars())
                .longContentChunkOverlapChars(longContent.getChunkOverlapChars())
                .longContentMaxPromptChunks(longContent.getMaxPromptChunks())
                .longContentMaxSummaryChars(longContent.getMaxSummaryChars())
                .longContentMaxRetrievalQueryChars(longContent.getMaxRetrievalQueryChars());
        if (engine.getFailurePolicies() != null) {
            engine.getFailurePolicies().forEach((agentName, policy) -> {
                try {
                    options.failurePolicy(agentName, AgentFailurePolicy.valueOf(policy));
                } catch (Exception ignored) {
                    // Ignore invalid config and let the agent's own failure policy apply.
                }
            });
        }
        return options;
    }

    @Bean
    @ConditionalOnMissingBean
    public AgentPlanner autoReviewAgentPlanner() {
        return new DefaultAgentPlanner();
    }

    @Bean
    @ConditionalOnMissingBean
    public AgentVoteAggregator autoReviewAgentVoteAggregator() {
        return new MajorityVoteAggregator();
    }

    @Bean
    @ConditionalOnMissingBean
    public AuditResultValidator autoReviewAgentResultValidator() {
        return new DefaultAuditResultValidator();
    }

    @Bean
    @ConditionalOnMissingBean
    public ResultReviewer autoReviewAgentResultReviewer() {
        return new ConservativeResultReviewer();
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "auto-review-agent.agents.media-signal",
            name = "enabled",
            havingValue = "true",
            matchIfMissing = true)
    public SpecializedAgent autoReviewAgentMediaSignalAgent(
            @Qualifier("autoReviewAgentModerationTool") ModerationTool moderationTool) {
        return new DefaultMediaSignalAgent(moderationTool);
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "auto-review-agent.agents.content-analysis",
            name = "enabled",
            havingValue = "true",
            matchIfMissing = true)
    public SpecializedAgent autoReviewAgentContentAnalysisAgent(ModelClient modelClient,
                                                                @Qualifier("autoReviewAgentPromptStore") PromptStore promptStore,
                                                                AutoReviewAgentProperties properties,
                                                                ObjectProvider<ObjectMapper> objectMapperProvider) {
        return new DefaultContentAnalysisAgent(
                modelClient,
                promptStore,
                properties.getDefaultModel(),
                objectMapperProvider.getIfAvailable(ObjectMapper::new),
                null);
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "auto-review-agent.agents.cognitive",
            name = "enabled",
            havingValue = "true",
            matchIfMissing = true)
    public SpecializedAgent autoReviewAgentCognitiveReasoningAgent(ModelClient modelClient,
                                                                   @Qualifier("autoReviewAgentPolicyRetriever") PolicyRetriever policyRetriever,
                                                                   @Qualifier("autoReviewAgentPromptStore") PromptStore promptStore,
                                                                   AutoReviewAgentProperties properties,
                                                                   ObjectProvider<ObjectMapper> objectMapperProvider) {
        return new DefaultCognitiveReasoningAgent(
                modelClient,
                policyRetriever,
                promptStore,
                properties.getDefaultModel(),
                properties.getAgents().getPolicyLimit(),
                objectMapperProvider.getIfAvailable(ObjectMapper::new),
                null);
    }

    @Bean
    @ConditionalOnMissingBean
    public ReviewAgentEngine reviewAgentEngine(AgentRegistry agentRegistry,
                                               TraceStore traceStore,
                                               ReviewEngineOptions options,
                                               AgentPlanner planner,
                                               AgentVoteAggregator voteAggregator,
                                               AuditResultValidator resultValidator,
                                               ResultReviewer resultReviewer,
                                               SkillExecutor skillExecutor) {
        return new DefaultReviewAgentEngine(
                agentRegistry.agents(),
                traceStore,
                options,
                planner,
                voteAggregator,
                resultValidator,
                resultReviewer,
                skillExecutor);
    }

    private <T> List<T> beansOfType(ListableBeanFactory beanFactory,
                                    Class<T> type,
                                    String excludedBeanName,
                                    Class<?> excludedClass) {
        List<T> beans = new ArrayList<>();
        String[] names = beanFactory.getBeanNamesForType(type, false, false);
        for (String name : names) {
            if (excludedBeanName.equals(name)) {
                continue;
            }
            T bean = beanFactory.getBean(name, type);
            if (excludedClass != null && excludedClass.isInstance(bean)) {
                continue;
            }
            beans.add(bean);
        }
        return beans;
    }
}
