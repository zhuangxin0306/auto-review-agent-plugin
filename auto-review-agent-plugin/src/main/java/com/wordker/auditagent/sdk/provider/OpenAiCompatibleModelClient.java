package com.wordker.auditagent.sdk.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.spi.provider.ModelCallRequest;
import com.wordker.auditagent.sdk.spi.provider.ModelClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class OpenAiCompatibleModelClient implements ModelClient {
    private final ObjectMapper objectMapper;
    private final Options options;
    private final HttpClient httpClient;
    private final AtomicInteger currentMinute = new AtomicInteger(-1);
    private final AtomicInteger requestCount = new AtomicInteger(0);
    private final AtomicInteger estimatedTokenCount = new AtomicInteger(0);

    public OpenAiCompatibleModelClient(Options options) {
        this(options, new ObjectMapper());
    }

    public OpenAiCompatibleModelClient(Options options, ObjectMapper objectMapper) {
        this.options = options != null ? options : new Options();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(this.options.timeoutSeconds()))
                .build();
    }

    @Override
    public String completeJson(ModelCallRequest request) {
        int estimatedTokens = estimateTokens(request.prompt());
        guardRateLimit(estimatedTokens);
        try {
            return callProvider(request.model(), request.prompt(), options.baseUrl(), options.apiKey());
        } catch (RuntimeException primaryFailure) {
            if (isBlank(options.fallbackApiKey()) || isBlank(options.fallbackBaseUrl())) {
                throw primaryFailure;
            }
            String fallbackModel = !isBlank(options.fallbackModel()) ? options.fallbackModel() : request.model();
            return callProvider(fallbackModel, request.prompt(), options.fallbackBaseUrl(), options.fallbackApiKey());
        }
    }

    private String callProvider(String model, String prompt, String providerBaseUrl, String providerApiKey) {
        if (isBlank(providerApiKey)) {
            throw new IllegalStateException("model api key is not configured");
        }
        if (isBlank(providerBaseUrl)) {
            throw new IllegalStateException("model base url is not configured");
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("messages", List.of(Map.of("role", "user", "content", prompt != null ? prompt : "")));
            body.put("response_format", Map.of("type", "json_object"));

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(providerBaseUrl.replaceAll("/+$", "") + "/chat/completions"))
                    .timeout(Duration.ofSeconds(options.timeoutSeconds()))
                    .header("Authorization", "Bearer " + providerApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("model call failed with status " + response.statusCode());
            }
            return response.body();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("model call failed", e);
        }
    }

    private void guardRateLimit(int estimatedTokens) {
        int minute = (int) (Instant.now().getEpochSecond() / 60);
        if (currentMinute.get() != minute) {
            currentMinute.set(minute);
            requestCount.set(0);
            estimatedTokenCount.set(0);
        }
        int requests = requestCount.incrementAndGet();
        int tokens = estimatedTokenCount.addAndGet(estimatedTokens);
        if (requests > options.maxRequestsPerMinute()
                || tokens > options.maxEstimatedTokensPerMinute()) {
            throw new IllegalStateException("model rate limit exceeded");
        }
    }

    private int estimateTokens(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return 1;
        }
        return Math.max(1, prompt.length() / 4);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static class Options {
        private String apiKey = "";
        private String baseUrl = "https://api.deepseek.com";
        private int timeoutSeconds = 90;
        private int maxRequestsPerMinute = 120;
        private int maxEstimatedTokensPerMinute = 120000;
        private String fallbackApiKey = "";
        private String fallbackBaseUrl = "";
        private String fallbackModel = "";

        public String apiKey() {
            return apiKey;
        }

        public Options apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public String baseUrl() {
            return baseUrl;
        }

        public Options baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        public int timeoutSeconds() {
            return timeoutSeconds;
        }

        public Options timeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
            return this;
        }

        public int maxRequestsPerMinute() {
            return maxRequestsPerMinute;
        }

        public Options maxRequestsPerMinute(int maxRequestsPerMinute) {
            this.maxRequestsPerMinute = maxRequestsPerMinute;
            return this;
        }

        public int maxEstimatedTokensPerMinute() {
            return maxEstimatedTokensPerMinute;
        }

        public Options maxEstimatedTokensPerMinute(int maxEstimatedTokensPerMinute) {
            this.maxEstimatedTokensPerMinute = maxEstimatedTokensPerMinute;
            return this;
        }

        public String fallbackApiKey() {
            return fallbackApiKey;
        }

        public Options fallbackApiKey(String fallbackApiKey) {
            this.fallbackApiKey = fallbackApiKey;
            return this;
        }

        public String fallbackBaseUrl() {
            return fallbackBaseUrl;
        }

        public Options fallbackBaseUrl(String fallbackBaseUrl) {
            this.fallbackBaseUrl = fallbackBaseUrl;
            return this;
        }

        public String fallbackModel() {
            return fallbackModel;
        }

        public Options fallbackModel(String fallbackModel) {
            this.fallbackModel = fallbackModel;
            return this;
        }
    }
}
