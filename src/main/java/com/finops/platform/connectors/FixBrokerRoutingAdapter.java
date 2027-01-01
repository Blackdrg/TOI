package com.finops.platform.connectors;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Concrete FIX / Broker order routing adapter with CircuitBreakerGuard.
 */
@Component
public class FixBrokerRoutingAdapter implements ExternalProviderAdapter<FixBrokerRoutingAdapter.RouteOrderRequest, Map<?, ?>> {

    private final CircuitBreakerGuard circuitBreaker = new CircuitBreakerGuard(3, 10_000);
    private final RestClient restClient;
    private final String apiKey;

    public FixBrokerRoutingAdapter(
            @Value("${finops.broker.base-url:https://broker-gateway.internal}") String baseUrl,
            @Value("${finops.broker.api-key:}") String apiKey) {
        this.restClient = ExternalProviderHttpSupport.buildRestClient(
                baseUrl, Duration.ofSeconds(2), Duration.ofSeconds(5));
        this.apiKey = apiKey;
    }

    @Override
    public String providerId() {
        return "fix-broker-gateway";
    }

    @Override
    public ProviderCategory category() {
        return ProviderCategory.FIX_BROKER;
    }

    @Override
    public Map<?, ?> execute(RouteOrderRequest request) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("FINOPS_BROKER_API_KEY is not configured");
        }
        return circuitBreaker.call(() -> ExternalProviderHttpSupport.executeWithRetry(
                providerId(), 2, 100, () -> restClient.post()
                        .uri("/v1/fix/orders")
                        .header("Authorization", "Bearer " + apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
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
                configured ? "Broker gateway key configured" : "FINOPS_BROKER_API_KEY missing",
                Instant.now());
    }

    public record RouteOrderRequest(
            String orderId,
            String symbol,
            String side,
            BigDecimal quantity,
            BigDecimal limitPrice,
            String venue) {}
}
