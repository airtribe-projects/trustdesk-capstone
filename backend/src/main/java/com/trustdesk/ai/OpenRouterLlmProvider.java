package com.trustdesk.ai;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "openrouter", matchIfMissing = true)
public class OpenRouterLlmProvider implements LlmProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(OpenRouterLlmProvider.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String chatModel;
    private final List<String> fallbackModels;
    private final String embeddingModel;
    private final int maxAttempts;
    private final Duration initialBackoff;

    public OpenRouterLlmProvider(RestClient.Builder restClientBuilder,
                                 ObjectMapper objectMapper,
                                 @Value("${app.ai.openrouter.base-url:https://openrouter.ai/api/v1}") String baseUrl,
                                 @Value("${app.ai.openrouter.api-key:}") String apiKey,
                                 @Value("${app.ai.openrouter.chat-model:openai/gpt-4o-mini}") String chatModel,
                                 @Value("${app.ai.openrouter.fallback-models:google/gemini-2.0-flash-001,openai/gpt-4.1-nano}")
                                 List<String> fallbackModels,
                                 @Value("${app.ai.openrouter.embedding-model:openai/text-embedding-3-small}") String embeddingModel,
                                 @Value("${app.ai.openrouter.connect-timeout:3s}") Duration connectTimeout,
                                 @Value("${app.ai.openrouter.read-timeout:30s}") Duration readTimeout,
                                 @Value("${app.ai.openrouter.max-attempts:3}") int maxAttempts,
                                 @Value("${app.ai.openrouter.initial-backoff:250ms}") Duration initialBackoff) {
        this.objectMapper = objectMapper;
        this.chatModel = chatModel;
        this.fallbackModels = deduplicateModels(chatModel, fallbackModels);
        this.embeddingModel = embeddingModel;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.initialBackoff = initialBackoff.isNegative() ? Duration.ZERO : initialBackoff;

        java.net.http.HttpClient httpClient = java.net.http.HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);

        this.restClient = restClientBuilder
                .baseUrl(removeTrailingSlash(baseUrl))
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("HTTP-Referer", "https://trustdesk.ai")
                .defaultHeader("X-Title", "TrustDesk")
                .build();
    }

    @Override
    public LlmResponse completeJson(String systemPrompt, String userPrompt, double temperature) {
        JsonNode response = executeWithRetry(() -> restClient.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "model", chatModel,
                        "models", fallbackModels,
                        "temperature", temperature,
                        "response_format", Map.of("type", "json_object"),
                        "messages", List.of(
                                Map.of("role", "system", "content", systemPrompt),
                                Map.of("role", "user", "content", userPrompt))))
                .retrieve()
                .body(JsonNode.class));

        JsonNode content = response == null ? null : response.path("choices").path(0).path("message").path("content");
        if (content == null || !content.isTextual()) {
            throw new OpenRouterProviderException("OpenRouter response did not contain a JSON message.");
        }
        try {
            JsonNode completion = objectMapper.readTree(content.asText());
            if (completion == null || !completion.isObject()) {
                throw new OpenRouterProviderException("OpenRouter completion was not a JSON object.");
            }
        } catch (JsonProcessingException exception) {
            throw new OpenRouterProviderException("OpenRouter completion was not valid JSON.", exception);
        }
        String responseModel = response.path("model").asText();
        String model = responseModel.isBlank() ? chatModel : responseModel;
        return new LlmResponse(content.asText(), model);
    }

    private List<String> deduplicateModels(String primaryModel, List<String> configuredFallbacks) {
        LinkedHashSet<String> models = new LinkedHashSet<>();
        if (primaryModel != null && !primaryModel.isBlank()) {
            models.add(primaryModel.trim());
        }
        if (configuredFallbacks != null) {
            configuredFallbacks.stream()
                    .filter(model -> model != null && !model.isBlank())
                    .map(String::trim)
                    .forEach(models::add);
        }
        return new ArrayList<>(models);
    }

    @Override
    @Nullable
    public float[] embed(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            JsonNode response = executeWithRetry(() -> restClient.post()
                    .uri("/embeddings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("model", embeddingModel, "input", text))
                    .retrieve()
                    .body(JsonNode.class));

            JsonNode vector = response == null ? null : response.path("data").path(0).path("embedding");
            if (vector == null || !vector.isArray() || vector.isEmpty()) {
                LOGGER.warn("OpenRouter embedding response was empty; hybrid retrieval will use lexical search");
                return null;
            }
            if (vector.size() != 1536) {
                LOGGER.warn("OpenRouter embedding dimension was {}; expected 1536; using lexical search",
                        vector.size());
                return null;
            }

            float[] embedding = new float[vector.size()];
            for (int index = 0; index < vector.size(); index++) {
                JsonNode value = vector.get(index);
                if (!value.isNumber()) {
                    LOGGER.warn("OpenRouter embedding contained a non-numeric value; using lexical search");
                    return null;
                }
                embedding[index] = value.floatValue();
                if (!Float.isFinite(embedding[index])) {
                    LOGGER.warn("OpenRouter embedding contained a non-finite value; using lexical search");
                    return null;
                }
            }
            return embedding;
        } catch (RestClientException | OpenRouterProviderException exception) {
            LOGGER.warn("OpenRouter embedding endpoint is unavailable; using lexical search: {}",
                    exception.getMessage());
            return null;
        }
    }

    private <T> T executeWithRetry(Supplier<T> request) {
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return request.get();
            } catch (HttpStatusCodeException exception) {
                int statusCode = exception.getStatusCode().value();
                if (!isRetryable(statusCode) || attempt == maxAttempts) {
                    throw new OpenRouterProviderException(
                            "OpenRouter request failed with HTTP " + statusCode, exception);
                }
                pauseBeforeRetry(attempt);
            } catch (ResourceAccessException exception) {
                if (attempt == maxAttempts) {
                    throw new OpenRouterProviderException("OpenRouter request timed out or could not connect",
                            exception);
                }
                pauseBeforeRetry(attempt);
            }
        }
        throw new OpenRouterProviderException("OpenRouter request failed after retries");
    }

    private void pauseBeforeRetry(int attempt) {
        long multiplier = 1L << Math.min(attempt - 1, 20);
        long delay;
        try {
            delay = Math.multiplyExact(initialBackoff.toMillis(), multiplier);
        } catch (ArithmeticException exception) {
            delay = Long.MAX_VALUE;
        }
        try {
            Thread.sleep(Math.min(delay, 30_000L));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new OpenRouterProviderException("Interrupted while waiting to retry OpenRouter request",
                    exception);
        }
    }

    private boolean isRetryable(int statusCode) {
        return statusCode == 429 || statusCode >= 500;
    }

    private String removeTrailingSlash(String value) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }

    public static final class OpenRouterProviderException extends RuntimeException {

        public OpenRouterProviderException(String message) {
            super(message);
        }

        public OpenRouterProviderException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
