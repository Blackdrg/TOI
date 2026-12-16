package com.finops.platform.workflow;

public record ApprovalGrantedEvent(
        String requestId,
        String requestType,
        String entityId,
        String payload,
        String maker,
        String checker) {
}
