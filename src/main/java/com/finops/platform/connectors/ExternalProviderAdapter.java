package com.finops.platform.connectors;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Clean external provider adapter contract (Sec 14) with built-in circuit breaker and health check
 * for Market Data, FIX/Broker routing, Fundamentals/News, and AI providers.
 */
public interface ExternalProviderAdapter<REQ, RES> {

    String providerId();

    ProviderCategory category();

    RES execute(REQ request);

    ProviderHealth health();

    enum ProviderCategory {
        MARKET_DATA,
        FIX_BROKER,
        FUNDAMENTALS_NEWS,
        AI_MODEL
    }

    record ProviderHealth(String providerId, ProviderCategory category, boolean healthy, String detail, Instant checkedAt) {}

    /**
     * Lightweight thread-safe circuit breaker for external vendor calls.
     */
    final class CircuitBreakerGuard {
        private final int failureThreshold;
        private final long resetTimeoutMs;
        private final AtomicInteger failures = new AtomicInteger(0);
        private final AtomicReference<Instant> openedAt = new AtomicReference<>(null);

        public CircuitBreakerGuard(int failureThreshold, long resetTimeoutMs) {
            this.failureThreshold = failureThreshold;
            this.resetTimeoutMs = resetTimeoutMs;
        }

        public <T> T call(Supplier<T> action) {
            Instant openTime = openedAt.get();
            if (openTime != null) {
                if (Instant.now().toEpochMilli() - openTime.toEpochMilli() < resetTimeoutMs) {
                    throw new IllegalStateException("Circuit breaker OPEN");
                }
                openedAt.set(null);
                failures.set(0);
            }
            try {
                T result = action.get();
                failures.set(0);
                return result;
            } catch (RuntimeException ex) {
                if (failures.incrementAndGet() >= failureThreshold) {
                    openedAt.compareAndSet(null, Instant.now());
                }
                throw ex;
            }
        }
    }
}
