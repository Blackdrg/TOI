package com.finops.platform.connectors;

/**
 * Boundary interface in connectors so execution/ledger can handle inbound FIX
 * execution reports and session lifecycle events without violating module boundaries.
 */
public interface FixExecutionReportListener {

    void onExecutionReport(FixExecutionReportEvent event);

    default void onSessionLogon(String sessionId) {
    }

    default void onSessionLogout(String sessionId) {
    }
}
