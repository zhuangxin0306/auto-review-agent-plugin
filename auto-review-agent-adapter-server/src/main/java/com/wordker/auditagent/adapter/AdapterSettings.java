package com.wordker.auditagent.adapter;

import com.wordker.auditagent.sdk.provider.OpenAiCompatibleModelClient;

final class AdapterSettings {
    private final int port;
    private final String host;
    private final String defaultModel;
    private final boolean serviceLoaderEnabled;
    private final OpenAiCompatibleModelClient.Options modelOptions;

    private AdapterSettings(int port,
                            String host,
                            String defaultModel,
                            boolean serviceLoaderEnabled,
                            OpenAiCompatibleModelClient.Options modelOptions) {
        this.port = port;
        this.host = host;
        this.defaultModel = defaultModel;
        this.serviceLoaderEnabled = serviceLoaderEnabled;
        this.modelOptions = modelOptions;
    }

    static AdapterSettings fromEnvironment() {
        OpenAiCompatibleModelClient.Options modelOptions = new OpenAiCompatibleModelClient.Options()
                .apiKey(env("AUTO_REVIEW_AGENT_MODEL_API_KEY", ""))
                .baseUrl(env("AUTO_REVIEW_AGENT_MODEL_BASE_URL", "https://api.deepseek.com"))
                .timeoutSeconds(intEnv("AUTO_REVIEW_AGENT_MODEL_TIMEOUT_SECONDS", 90))
                .maxRequestsPerMinute(intEnv("AUTO_REVIEW_AGENT_MODEL_MAX_REQUESTS_PER_MINUTE", 120))
                .maxEstimatedTokensPerMinute(intEnv("AUTO_REVIEW_AGENT_MODEL_MAX_TOKENS_PER_MINUTE", 120000))
                .fallbackApiKey(env("AUTO_REVIEW_AGENT_MODEL_FALLBACK_API_KEY", ""))
                .fallbackBaseUrl(env("AUTO_REVIEW_AGENT_MODEL_FALLBACK_BASE_URL", ""))
                .fallbackModel(env("AUTO_REVIEW_AGENT_MODEL_FALLBACK_MODEL", ""));
        return new AdapterSettings(
                intEnv("AUTO_REVIEW_AGENT_PORT", 18080),
                env("AUTO_REVIEW_AGENT_HOST", "0.0.0.0"),
                env("AUTO_REVIEW_AGENT_DEFAULT_MODEL", "deepseek-chat"),
                booleanEnv("AUTO_REVIEW_AGENT_SERVICE_LOADER_ENABLED", true),
                modelOptions);
    }

    int port() {
        return port;
    }

    String host() {
        return host;
    }

    String defaultModel() {
        return defaultModel;
    }

    boolean serviceLoaderEnabled() {
        return serviceLoaderEnabled;
    }

    OpenAiCompatibleModelClient.Options modelOptions() {
        return modelOptions;
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value != null && !value.isBlank() ? value : fallback;
    }

    private static int intEnv(String name, int fallback) {
        try {
            return Integer.parseInt(env(name, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean booleanEnv(String name, boolean fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : Boolean.parseBoolean(value);
    }
}
