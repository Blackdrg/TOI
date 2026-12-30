package com.finops.platform.common;

import java.time.Instant;
import org.slf4j.MDC;

/**
 * Standardized API response envelope for TOI v1 endpoints.
 */
public record ApiResponse<T>(boolean success, T data, Meta meta) {

    public record Meta(String requestId, String timestamp) {
    }

    public static <T> ApiResponse<T> ok(T data) {
        String reqId = MDC.get(RequestCorrelationFilter.MDC_KEY);
        return new ApiResponse<>(true, data, new Meta(reqId != null ? reqId : "", Instant.now().toString()));
    }

    public static <T> ApiResponse<T> error(T errorDetails) {
        String reqId = MDC.get(RequestCorrelationFilter.MDC_KEY);
        return new ApiResponse<>(false, errorDetails, new Meta(reqId != null ? reqId : "", Instant.now().toString()));
    }
}
