package com.finops.platform.connectors;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Concrete Market Data REST adapter with CircuitBreakerGuard, timeouts, and retries.
 */
@Component
public class MarketDataProviderAdapter implements ExternalProviderAdapter<String, Map<?, ?>> {

    private final CircuitBreakerGuard circuitBreaker = new CircuitBreakerGuard(5, 15_000);
    private final RestClient restClient;
    private final String apiKey;

    public MarketDataProviderAdapter(
            @Value("${finops.marketdata.base-url:https://api.polygon.io}") String baseUrl,
            @Value("${finops.marketdata.api-key:}") String apiKey) {
        this.restClient = ExternalProviderHttpSupport.buildRestClient(
                baseUrl, Duration.ofSeconds(3), Duration.ofSeconds(5));
        this.apiKey = apiKey;
    }

    @Override
    public String providerId() {
        return "market-data-rest";
    }

    @Override
    public ProviderCategory category() {
        return ProviderCategory.MARKET_DATA;
    }

    @Override
    public Map<?, ?> execute(String symbol) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("FINOPS_MARKETDATA_API_KEY is not configured");
        }
        return circuitBreaker.call(() -> ExternalProviderHttpSupport.executeWithRetry(
                providerId(), 3, 150, () -> restClient.get()
                        .uri("/v2/last/trade/{symbol}?apiKey={key}", symbol, apiKey)
                        .retrieve()
                        .body(Map.class)));
    }

    @Override
    public ProviderHealth health() {
        boolean configured = apiKey != null && !apiKey.isBlank();
        return new ProviderHealth(
                providerId(),
                category(),
                configured,
                configured ? "Market data key configured" : "FINOPS_MARKETDATA_API_KEY missing",
                Instant.now());
    }
}
