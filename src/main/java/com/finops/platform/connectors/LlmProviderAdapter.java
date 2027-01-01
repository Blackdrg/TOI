package com.finops.platform.connectors;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Concrete LLM provider adapter (Sec 14) with CircuitBreakerGuard.
 */
@Component
public class LlmProviderAdapter implements ExternalProviderAdapter<LlmProviderAdapter.LlmRequest, String> {

    private final CircuitBreakerGuard circuitBreaker = new CircuitBreakerGuard(5, 30_000);
    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public LlmProviderAdapter(
            @Value("${finops.ai.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${finops.ai.api-key:}") String apiKey,
            @Value("${finops.ai.model:gpt-4o-mini}") String model) {
        this.restClient = ExternalProviderHttpSupport.buildRestClient(
                baseUrl, Duration.ofSeconds(5), Duration.ofSeconds(30));
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public String providerId() {
        return "openai-compatible-llm";
    }

    @Override
    public ProviderCategory category() {
        return ProviderCategory.AI_MODEL;
    }

    @Override
    public String execute(LlmRequest request) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("FINOPS_AI_API_KEY is not configured for live LLM calls");
        }
        return circuitBreaker.call(() -> ExternalProviderHttpSupport.executeWithRetry(providerId(), 2, 250, () -> {
            Map<?, ?> response = restClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "model", model,
                            "messages", List.of(
                                    Map.of("role", "system", "content", request.systemContext()),
                                    Map.of("role", "user", "content", request.prompt()))))
                    .retrieve()
                    .body(Map.class);
            if (response == null || !response.containsKey("choices")) {
                throw new IllegalStateException("Empty LLM response");
            }
            List<?> choices = (List<?>) response.get("choices");
            Map<?, ?> first = (Map<?, ?>) choices.get(0);
            Map<?, ?> message = (Map<?, ?>) first.get("message");
            return String.valueOf(message.get("content"));
        }));
    }

    @Override
    public ProviderHealth health() {
        boolean configured = apiKey != null && !apiKey.isBlank();
        return new ProviderHealth(
                providerId(),
                category(),
                configured,
                configured ? "API key configured" : "FINOPS_AI_API_KEY missing",
                Instant.now());
    }

    public record LlmRequest(String systemContext, String prompt) {}
}
