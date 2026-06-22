package com.wordker.auditagent.sdk.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OpenAiCompatibleEmbeddingModelClient implements EmbeddingModelClient {
    private final Options options;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiCompatibleEmbeddingModelClient(Options options) {
        this(options, new ObjectMapper());
    }

    public OpenAiCompatibleEmbeddingModelClient(Options options, ObjectMapper objectMapper) {
        this.options = options != null ? options : new Options();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(this.options.timeoutSeconds()))
                .build();
    }

    @Override
    public EmbeddingResult embed(EmbeddingRequest request) {
        String model = request.model() != null && !request.model().isBlank()
                ? request.model()
                : options.model();
        if (isBlank(options.apiKey())) {
            throw new IllegalStateException("embedding api key is not configured");
        }
        if (isBlank(options.baseUrl())) {
            throw new IllegalStateException("embedding base url is not configured");
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("input", request.text() != null ? request.text() : "");

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(options.baseUrl().replaceAll("/+$", "") + "/embeddings"))
                    .timeout(Duration.ofSeconds(options.timeoutSeconds()))
                    .header("Authorization", "Bearer " + options.apiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("embedding call failed with status " + response.statusCode());
            }
            var root = objectMapper.readTree(response.body());
            var embedding = root.path("data").path(0).path("embedding");
            List<Double> vector = new ArrayList<>();
            for (var value : embedding) {
                vector.add(value.asDouble());
            }
            if (vector.isEmpty()) {
                throw new IllegalStateException("embedding response did not contain a vector");
            }
            String responseModel = root.path("model").asText(model);
            return new EmbeddingResult(responseModel, vector);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("embedding call failed", e);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static class Options {
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com/v1";
        private String model = "text-embedding-3-small";
        private int timeoutSeconds = 60;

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

        public String model() {
            return model;
        }

        public Options model(String model) {
            this.model = model;
            return this;
        }

        public int timeoutSeconds() {
            return timeoutSeconds;
        }

        public Options timeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
            return this;
        }
    }
}
