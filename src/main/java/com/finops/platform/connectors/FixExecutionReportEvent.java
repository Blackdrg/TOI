package com.finops.platform.connectors;

import java.math.BigDecimal;

public record FixExecutionReportEvent(
        String sessionId,
        String clientOrderId,
        String execId,
        char execType,
        char ordStatus,
        BigDecimal lastQty,
        BigDecimal lastPx,
        BigDecimal leavesQty,
        String venue,
        String text) {
}
