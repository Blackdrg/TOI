package com.finops.platform.connectors;

import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Shared HTTP client factory, bounded retry, and structured error mapping for external adapters.
 */
final class ExternalProviderHttpSupport {

    private ExternalProviderHttpSupport() {}

    static RestClient buildRestClient(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    static <T> T executeWithRetry(String providerId, int maxAttempts, long initialBackoffMs, Supplier<T> action) {
        RuntimeException lastException = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return action.get();
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().is4xxClientError()) {
                    throw new IllegalStateException(
                            providerId + " rejected request with HTTP " + ex.getStatusCode().value(), ex);
                }
                lastException = new IllegalStateException(
                        providerId + " returned HTTP " + ex.getStatusCode().value(), ex);
            } catch (ResourceAccessException ex) {
                lastException = new IllegalStateException(
                        providerId + " network/timeout error: " + ex.getMessage(), ex);
            }
            if (attempt < maxAttempts) {
                try {
                    Thread.sleep(initialBackoffMs * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(providerId + " interrupted during retry backoff", ie);
                }
            }
        }
        throw lastException != null ? lastException : new IllegalStateException(providerId + " failed");
    }
}
