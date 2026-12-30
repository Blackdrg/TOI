package com.finops.platform.common;

import java.time.Instant;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static Map<String, Object> errorBody(String error, String message) {
        String reqId = MDC.get(RequestCorrelationFilter.MDC_KEY);
        return Map.of(
                "success", false,
                "timestamp", Instant.now().toString(),
                "requestId", reqId != null ? reqId : "",
                "error", error,
                "message", message != null ? message : "");
    }

    @ExceptionHandler(MissingDataException.class)
    public ResponseEntity<Map<String, Object>> handleMissingData(MissingDataException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorBody("MISSING_DATA", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorBody("INVALID_ARGUMENT", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorBody("CONFLICT", ex.getMessage()));
    }
}
