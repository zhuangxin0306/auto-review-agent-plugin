package com.wordker.auditagent.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.engine.runtime.ReviewAgentRuntimeBuilder;
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class ReviewAgentAdapterApplication {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private ReviewAgentAdapterApplication() {
    }

    public static void main(String[] args) throws Exception {
        String command = args.length > 0 ? args[0] : "serve";
        AdapterSettings settings = AdapterSettings.fromEnvironment();
        ReviewAgentEngine engine = engine(settings);
        if ("review".equalsIgnoreCase(command)) {
            reviewFromCli(engine, args);
            return;
        }
        if ("serve".equalsIgnoreCase(command)) {
            serve(engine, settings);
            return;
        }
        usage();
        System.exit(2);
    }

    private static ReviewAgentEngine engine(AdapterSettings settings) {
        return new ReviewAgentRuntimeBuilder()
                .objectMapper(OBJECT_MAPPER)
                .modelOptions(settings.modelOptions())
                .defaultModel(settings.defaultModel())
                .serviceLoaderEnabled(settings.serviceLoaderEnabled())
                .build();
    }

    private static void serve(ReviewAgentEngine engine, AdapterSettings settings) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(settings.host(), settings.port()), 0);
        server.createContext("/health", exchange -> writeJson(exchange, 200, Map.of("status", "UP")));
        server.createContext("/review", exchange -> handleReview(exchange, engine));
        server.createContext("/api/review", exchange -> handleReview(exchange, engine));
        server.start();
        System.out.println("AutoReviewAgent adapter listening on http://" + settings.host() + ":" + settings.port());
    }

    private static void handleReview(HttpExchange exchange, ReviewAgentEngine engine) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            writeJson(exchange, 405, Map.of("error", "method_not_allowed"));
            return;
        }
        try (InputStream body = exchange.getRequestBody()) {
            AuditRequest request = OBJECT_MAPPER.readValue(body, AuditRequest.class);
            AuditResult result = engine.review(request);
            writeJson(exchange, 200, result);
        } catch (Exception e) {
            writeJson(exchange, 500, Map.of(
                    "error", "review_failed",
                    "message", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        }
    }

    private static void reviewFromCli(ReviewAgentEngine engine, String[] args) throws IOException {
        byte[] input = args.length > 1
                ? Files.readAllBytes(Path.of(args[1]))
                : System.in.readAllBytes();
        AuditRequest request = OBJECT_MAPPER.readValue(input, AuditRequest.class);
        AuditResult result = engine.review(request);
        System.out.println(OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(result));
    }

    private static void writeJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] response = OBJECT_MAPPER.writeValueAsBytes(body);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private static void usage() {
        System.err.println("""
                Usage:
                  java -jar auto-review-agent-adapter-server.jar serve
                  java -jar auto-review-agent-adapter-server.jar review [request.json]

                Environment:
                  AUTO_REVIEW_AGENT_HOST=0.0.0.0
                  AUTO_REVIEW_AGENT_PORT=18080
                  AUTO_REVIEW_AGENT_DEFAULT_MODEL=deepseek-chat
                  AUTO_REVIEW_AGENT_MODEL_API_KEY=...
                  AUTO_REVIEW_AGENT_MODEL_BASE_URL=https://api.deepseek.com
                """.stripIndent().trim());
    }
}
