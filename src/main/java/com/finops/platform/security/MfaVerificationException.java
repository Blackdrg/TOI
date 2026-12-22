package com.finops.platform.security;

import org.springframework.security.access.AccessDeniedException;

public class MfaVerificationException extends AccessDeniedException {

    private final String errorCode;

    public MfaVerificationException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
