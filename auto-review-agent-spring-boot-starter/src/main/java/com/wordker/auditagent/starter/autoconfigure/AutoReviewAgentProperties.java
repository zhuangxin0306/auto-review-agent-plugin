package com.wordker.auditagent.starter.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.HashMap;
import java.util.Map;

@ConfigurationProperties(prefix = "auto-review-agent")
public class AutoReviewAgentProperties {
    private boolean enabled = true;
    private String defaultModel = "deepseek-chat";
    private Model model = new Model();
    private Embedding embedding = new Embedding();
    private Agents agents = new Agents();
    private Engine engine = new Engine();
    private LongContent longContent = new LongContent();
    private Plugins plugins = new Plugins();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    public Model getModel() {
        return model;
    }

    public void setModel(Model model) {
        this.model = model;
    }

    public Embedding getEmbedding() {
        return embedding;
    }

    public void setEmbedding(Embedding embedding) {
        this.embedding = embedding;
    }

    public Agents getAgents() {
        return agents;
    }

    public void setAgents(Agents agents) {
        this.agents = agents;
    }

    public Engine getEngine() {
        return engine;
    }

    public void setEngine(Engine engine) {
        this.engine = engine;
    }

    public LongContent getLongContent() {
        return longContent;
    }

    public void setLongContent(LongContent longContent) {
        this.longContent = longContent;
    }

    public Plugins getPlugins() {
        return plugins;
    }

    public void setPlugins(Plugins plugins) {
        this.plugins = plugins;
    }

    public static class Model {
        private String apiKey = "";
        private String baseUrl = "https://api.deepseek.com";
        private int timeoutSeconds = 90;
        private int maxRequestsPerMinute = 120;
        private int maxEstimatedTokensPerMinute = 120000;
        private String fallbackApiKey = "";
        private String fallbackBaseUrl = "";
        private String fallbackModel = "";

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public int getMaxRequestsPerMinute() {
            return maxRequestsPerMinute;
        }

        public void setMaxRequestsPerMinute(int maxRequestsPerMinute) {
            this.maxRequestsPerMinute = maxRequestsPerMinute;
        }

        public int getMaxEstimatedTokensPerMinute() {
            return maxEstimatedTokensPerMinute;
        }

        public void setMaxEstimatedTokensPerMinute(int maxEstimatedTokensPerMinute) {
            this.maxEstimatedTokensPerMinute = maxEstimatedTokensPerMinute;
        }

        public String getFallbackApiKey() {
            return fallbackApiKey;
        }

        public void setFallbackApiKey(String fallbackApiKey) {
            this.fallbackApiKey = fallbackApiKey;
        }

        public String getFallbackBaseUrl() {
            return fallbackBaseUrl;
        }

        public void setFallbackBaseUrl(String fallbackBaseUrl) {
            this.fallbackBaseUrl = fallbackBaseUrl;
        }

        public String getFallbackModel() {
            return fallbackModel;
        }

        public void setFallbackModel(String fallbackModel) {
            this.fallbackModel = fallbackModel;
        }
    }

    public static class Embedding {
        private String provider = "hashing";
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com/v1";
        private String model = "text-embedding-3-small";
        private int timeoutSeconds = 60;

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }
    }

    @SuppressWarnings("deprecation")
    public static class Agents {
        private AgentToggle mediaSignal = new AgentToggle();
        private AgentToggle contentAnalysis = new AgentToggle();
        /**
         * @deprecated Use contentAnalysis.
         */
        @Deprecated
        private AgentToggle linguistics = new AgentToggle();
        private AgentToggle cognitive = new AgentToggle();
        private int policyLimit = 6;

        public AgentToggle getMediaSignal() {
            return mediaSignal;
        }

        public void setMediaSignal(AgentToggle mediaSignal) {
            this.mediaSignal = mediaSignal;
        }

        public AgentToggle getContentAnalysis() {
            return contentAnalysis;
        }

        public void setContentAnalysis(AgentToggle contentAnalysis) {
            this.contentAnalysis = contentAnalysis;
        }

        /**
         * @deprecated Use {@link #getContentAnalysis()}.
         */
        @Deprecated
        public AgentToggle getLinguistics() {
            return linguistics;
        }

        /**
         * @deprecated Use {@link #setContentAnalysis(AgentToggle)}.
         */
        @Deprecated
        public void setLinguistics(AgentToggle linguistics) {
            this.linguistics = linguistics;
        }

        public AgentToggle getCognitive() {
            return cognitive;
        }

        public void setCognitive(AgentToggle cognitive) {
            this.cognitive = cognitive;
        }

        public int getPolicyLimit() {
            return policyLimit;
        }

        public void setPolicyLimit(int policyLimit) {
            this.policyLimit = policyLimit;
        }
    }

    public static class Engine {
        private boolean conditionalRoutingEnabled = true;
        private boolean parallelExecutionEnabled = true;
        private boolean votingEnabled = true;
        private boolean reflectionEnabled = true;
        private boolean schemaValidationEnabled = true;
        private int parallelism = Math.max(2, Runtime.getRuntime().availableProcessors());
        private double minimumConfidenceForAutoDecision = 0.35d;
        private Map<String, String> failurePolicies = new HashMap<>();

        public boolean isConditionalRoutingEnabled() {
            return conditionalRoutingEnabled;
        }

        public void setConditionalRoutingEnabled(boolean conditionalRoutingEnabled) {
            this.conditionalRoutingEnabled = conditionalRoutingEnabled;
        }

        public boolean isParallelExecutionEnabled() {
            return parallelExecutionEnabled;
        }

        public void setParallelExecutionEnabled(boolean parallelExecutionEnabled) {
            this.parallelExecutionEnabled = parallelExecutionEnabled;
        }

        public boolean isVotingEnabled() {
            return votingEnabled;
        }

        public void setVotingEnabled(boolean votingEnabled) {
            this.votingEnabled = votingEnabled;
        }

        public boolean isReflectionEnabled() {
            return reflectionEnabled;
        }

        public void setReflectionEnabled(boolean reflectionEnabled) {
            this.reflectionEnabled = reflectionEnabled;
        }

        public boolean isSchemaValidationEnabled() {
            return schemaValidationEnabled;
        }

        public void setSchemaValidationEnabled(boolean schemaValidationEnabled) {
            this.schemaValidationEnabled = schemaValidationEnabled;
        }

        public int getParallelism() {
            return parallelism;
        }

        public void setParallelism(int parallelism) {
            this.parallelism = parallelism;
        }

        public double getMinimumConfidenceForAutoDecision() {
            return minimumConfidenceForAutoDecision;
        }

        public void setMinimumConfidenceForAutoDecision(double minimumConfidenceForAutoDecision) {
            this.minimumConfidenceForAutoDecision = minimumConfidenceForAutoDecision;
        }

        public Map<String, String> getFailurePolicies() {
            return failurePolicies;
        }

        public void setFailurePolicies(Map<String, String> failurePolicies) {
            this.failurePolicies = failurePolicies;
        }
    }

    public static class LongContent {
        private boolean enabled = true;
        private int maxPromptChars = 12000;
        private int chunkSizeChars = 4000;
        private int chunkOverlapChars = 300;
        private int maxPromptChunks = 8;
        private int maxSummaryChars = 3000;
        private int maxRetrievalQueryChars = 6000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getMaxPromptChars() {
            return maxPromptChars;
        }

        public void setMaxPromptChars(int maxPromptChars) {
            this.maxPromptChars = maxPromptChars;
        }

        public int getChunkSizeChars() {
            return chunkSizeChars;
        }

        public void setChunkSizeChars(int chunkSizeChars) {
            this.chunkSizeChars = chunkSizeChars;
        }

        public int getChunkOverlapChars() {
            return chunkOverlapChars;
        }

        public void setChunkOverlapChars(int chunkOverlapChars) {
            this.chunkOverlapChars = chunkOverlapChars;
        }

        public int getMaxPromptChunks() {
            return maxPromptChunks;
        }

        public void setMaxPromptChunks(int maxPromptChunks) {
            this.maxPromptChunks = maxPromptChunks;
        }

        public int getMaxSummaryChars() {
            return maxSummaryChars;
        }

        public void setMaxSummaryChars(int maxSummaryChars) {
            this.maxSummaryChars = maxSummaryChars;
        }

        public int getMaxRetrievalQueryChars() {
            return maxRetrievalQueryChars;
        }

        public void setMaxRetrievalQueryChars(int maxRetrievalQueryChars) {
            this.maxRetrievalQueryChars = maxRetrievalQueryChars;
        }
    }

    public static class AgentToggle {
        private boolean enabled = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static class Plugins {
        private boolean serviceLoaderEnabled = true;

        public boolean isServiceLoaderEnabled() {
            return serviceLoaderEnabled;
        }

        public void setServiceLoaderEnabled(boolean serviceLoaderEnabled) {
            this.serviceLoaderEnabled = serviceLoaderEnabled;
        }
    }
}
