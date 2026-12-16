package com.trustdesk.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class OpenRouterLlmProviderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void sendsDeduplicatedModelPriorityAndRecordsActualResponseModel() throws IOException {
        AtomicReference<JsonNode> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requestBody.set(objectMapper.readTree(exchange.getRequestBody()));
            byte[] response = """
                    {"model":"fallback/provider-model","choices":[{"message":{"content":"{\\"ok\\":true}"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(response);
            }
        });
        server.start();

        try {
            OpenRouterLlmProvider provider = new OpenRouterLlmProvider(
                    RestClient.builder(),
                    objectMapper,
                    "http://localhost:" + server.getAddress().getPort() + "/v1",
                    "test-key",
                    "primary/model",
                    List.of("fallback/first", " primary/model ", " ", "fallback/second", "fallback/first"),
                    "embedding/model",
                    Duration.ofSeconds(1),
                    Duration.ofSeconds(3),
                    1,
                    Duration.ZERO);

            LlmResponse response = provider.completeJson("system", "user", 0.0);

            assertThat(requestBody.get().path("model").asText()).isEqualTo("primary/model");
            assertThat(requestBody.get().path("models"))
                    .extracting(JsonNode::asText)
                    .containsExactly("primary/model", "fallback/first", "fallback/second");
            assertThat(response.model()).isEqualTo("fallback/provider-model");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void usesConfiguredPrimaryWhenResponseOmitsModel() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] response = """
                    {"choices":[{"message":{"content":"{\\"ok\\":true}"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(response);
            }
        });
        server.start();

        try {
            OpenRouterLlmProvider provider = new OpenRouterLlmProvider(
                    RestClient.builder(),
                    objectMapper,
                    "http://localhost:" + server.getAddress().getPort() + "/v1",
                    "test-key",
                    "primary/model",
                    List.of(),
                    "embedding/model",
                    Duration.ofSeconds(1),
                    Duration.ofSeconds(3),
                    1,
                    Duration.ZERO);

            assertThat(provider.completeJson("system", "user", 0.0).model()).isEqualTo("primary/model");
        } finally {
            server.stop(0);
        }
    }
}
