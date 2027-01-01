package com.finops.platform.connectors;

import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Concrete Fundamentals & News adapter with CircuitBreakerGuard.
 */
@Component
public class FundamentalsNewsAdapter implements ExternalProviderAdapter<String, Map<?, ?>> {

    private final CircuitBreakerGuard circuitBreaker = new CircuitBreakerGuard(5, 30_000);
    private final RestClient restClient;
    private final String apiKey;

    public FundamentalsNewsAdapter(
            @Value("${finops.news.base-url:https://finnhub.io/api/v1}") String baseUrl,
            @Value("${finops.news.api-key:}") String apiKey) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    @Override
    public String providerId() {
        return "fundamentals-news-rest";
    }

    @Override
    public ProviderCategory category() {
        return ProviderCategory.FUNDAMENTALS_NEWS;
    }

    @Override
    public Map<?, ?> execute(String symbol) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("FINOPS_NEWS_API_KEY is not configured");
        }
        return circuitBreaker.call(() -> restClient.get()
                .uri("/company-news?symbol={symbol}&token={key}", symbol, apiKey)
                .retrieve()
                .body(Map.class));
    }

    @Override
    public ProviderHealth health() {
        boolean configured = apiKey != null && !apiKey.isBlank();
        return new ProviderHealth(
                providerId(),
                category(),
                configured,
                configured ? "News API key configured" : "FINOPS_NEWS_API_KEY missing",
                Instant.now());
    }
}
