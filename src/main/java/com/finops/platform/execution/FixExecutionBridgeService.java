package com.finops.platform.execution;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.connectors.FixExecutionReportEvent;
import com.finops.platform.connectors.FixExecutionReportListener;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import quickfix.field.ExecType;
import quickfix.field.OrdStatus;

/**
 * Bridges inbound FIX ExecutionReports from FixOrderGateway to OrderExecutionService and the ledger.
 */
@Service
public class FixExecutionBridgeService implements FixExecutionReportListener {

    private final ExecutionOrderRepository orderRepository;
    private final OrderExecutionService executionService;
    private final AuditLogService auditLogService;
    private final String fixActor;

    private final Set<String> processedExecIds = ConcurrentHashMap.newKeySet();
    private final Set<String> loggedOutSessions = ConcurrentHashMap.newKeySet();
    private final Set<String> activeSessions = ConcurrentHashMap.newKeySet();
    private final AtomicInteger reconnectCount = new AtomicInteger(0);

    public FixExecutionBridgeService(
            ExecutionOrderRepository orderRepository,
            OrderExecutionService executionService,
            AuditLogService auditLogService,
            @Value("${finops.scheduler.actor:svc_scheduler}") String fixActor) {
        this.orderRepository = orderRepository;
        this.executionService = executionService;
        this.auditLogService = auditLogService;
        this.fixActor = fixActor;
    }

    @Override
    @Transactional
    public void onExecutionReport(FixExecutionReportEvent event) {
        LocalDate tradeDate = LocalDate.now(ZoneOffset.UTC);
        String dedupKey = event.venue() + "|" + event.sessionId() + "|" + tradeDate + "|" + event.execId();
        if (event.execId() != null && !processedExecIds.add(dedupKey)) {
            auditLogService.record(fixActor, "FIX_EXEC_DUPLICATE_IGNORED", "EXECUTION_ORDER",
                    event.clientOrderId(), "key=" + dedupKey, Instant.now());
            return;
        }
        ExecutionOrder order = orderRepository.findByClientOrderId(event.clientOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown ClOrdID: " + event.clientOrderId()));

        if (event.execType() == ExecType.REJECTED || event.ordStatus() == OrdStatus.REJECTED) {
            if (order.getState() != OrderState.REJECTED) {
                order.reject(event.text() != null ? event.text() : "FIX_VENUE_REJECT");
                orderRepository.save(order);
                auditLogService.record(fixActor, "ORDER_REJECTED_BY_VENUE", "EXECUTION_ORDER",
                        order.getOrderId(), order.getRejectReason(), Instant.now());
            }
            return;
        }

        if (event.execType() == ExecType.CANCELED || event.ordStatus() == OrdStatus.CANCELED) {
            if (order.getState() != OrderState.CANCELLED) {
                order.transitionTo(OrderState.CANCELLED);
                orderRepository.save(order);
                auditLogService.record(fixActor, "ORDER_CANCELLED_BY_VENUE", "EXECUTION_ORDER",
                        order.getOrderId(), event.text() != null ? event.text() : "FIX_CANCEL", Instant.now());
            }
            return;
        }

        if ((event.execType() == ExecType.TRADE
                || event.execType() == ExecType.PARTIAL_FILL
                || event.execType() == ExecType.FILL)
                && event.lastQty() != null && event.lastQty().compareTo(BigDecimal.ZERO) > 0) {
            executionService.recordFill(
                    order.getOrderId(),
                    event.venue(),
                    event.lastQty(),
                    event.lastPx(),
                    fixActor,
                    event.execId(),
                    event.sessionId(),
                    tradeDate);
        }
    }

    @Override
    public void onSessionLogon(String sessionId) {
        activeSessions.add(sessionId);
        if (loggedOutSessions.remove(sessionId)) {
            reconnectCount.incrementAndGet();
            auditLogService.record(fixActor, "FIX_SESSION_RECONNECTED", "FIX_SESSION",
                    sessionId, "reconnects=" + reconnectCount.get(), Instant.now());
        } else {
            auditLogService.record(fixActor, "FIX_SESSION_LOGON", "FIX_SESSION", sessionId, "connected", Instant.now());
        }
    }

    @Override
    public void onSessionLogout(String sessionId) {
        activeSessions.remove(sessionId);
        loggedOutSessions.add(sessionId);
        auditLogService.record(fixActor, "FIX_SESSION_LOGOUT", "FIX_SESSION", sessionId, "disconnected", Instant.now());
    }

    public int getReconnectCount() {
        return reconnectCount.get();
    }

    public boolean isSessionActive(String sessionId) {
        return activeSessions.contains(sessionId);
    }
}
