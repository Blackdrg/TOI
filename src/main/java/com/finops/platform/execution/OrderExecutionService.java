package com.finops.platform.execution;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.risk.RiskManagementService;
import com.finops.platform.security.TenantAccessService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Order and Execution Management Service with strict state machine, pre-trade controls,
 * implementation shortfall tracking, and kill-switch support.
 */
@Service
public class OrderExecutionService {

    private final ExecutionOrderRepository orderRepository;
    private final ExecutionFillRepository fillRepository;
    private final PreTradeControlService preTradeControls;
    private final KillSwitchService killSwitchService;
    private final TradeIngestionService tradeIngestionService;
    private final AuditLogService auditLogService;
    private final TenantAccessService tenantAccessService;
    private final RiskManagementService riskManagementService;

    public OrderExecutionService(
            ExecutionOrderRepository orderRepository,
            ExecutionFillRepository fillRepository,
            PreTradeControlService preTradeControls,
            KillSwitchService killSwitchService,
            TradeIngestionService tradeIngestionService,
            AuditLogService auditLogService,
            TenantAccessService tenantAccessService,
            RiskManagementService riskManagementService) {
        this.orderRepository = orderRepository;
        this.fillRepository = fillRepository;
        this.preTradeControls = preTradeControls;
        this.killSwitchService = killSwitchService;
        this.tradeIngestionService = tradeIngestionService;
        this.auditLogService = auditLogService;
        this.tenantAccessService = tenantAccessService;
        this.riskManagementService = riskManagementService;
    }

    @Transactional
    public ExecutionOrder submitOrder(SubmitOrderCommand cmd, String actor) {
        tenantAccessService.assertCanAccessAccount(actor, cmd.accountId());
        BigDecimal qty = DecimalRules.scaleQuantity(DecimalRules.requirePositive(cmd.quantity(), "quantity"), "quantity");
        BigDecimal limitPx = DecimalRules.scalePrice(DecimalRules.requirePositive(cmd.limitPrice(), "limitPrice"), "limitPrice");
        BigDecimal decisionPx = DecimalRules.scalePrice(DecimalRules.requirePositive(cmd.decisionPrice(), "decisionPrice"), "decisionPrice");

        Instant now = Instant.now();
        ExecutionOrder order = new ExecutionOrder(
                UUID.randomUUID().toString(),
                cmd.clientOrderId(),
                cmd.accountId(),
                cmd.instrumentId(),
                cmd.side(),
                qty,
                limitPx,
                decisionPx,
                cmd.strategy(),
                cmd.targetVenue(),
                new BitemporalTimestamp(now, now));

        var check = preTradeControls.validate(
                cmd.clientOrderId(), qty, limitPx, cmd.referencePrice(), cmd.currentPositionQty());
        if (!check.passed()) {
            order.reject(check.reason());
            auditLogService.record(actor, "ORDER_REJECTED", "EXECUTION_ORDER",
                    order.getOrderId(), check.reason(), now);
            if ("DUPLICATE_CLIENT_ORDER_ID".equals(check.reason())) {
                return order;
            }
            return orderRepository.save(order);
        }

        if (riskManagementService.isVarBreachBlocking(cmd.accountId(), now)
                && !isRiskReducing(cmd.side(), qty, cmd.currentPositionQty())) {
            String reason = "VAR_BREACH_RISK_INCREASING_BLOCKED";
            order.reject(reason);
            auditLogService.record(actor, "ORDER_REJECTED", "EXECUTION_ORDER", order.getOrderId(), reason, now);
            return orderRepository.save(order);
        }

        order.transitionTo(OrderState.PENDING_NEW);
        order.transitionTo(OrderState.OPEN);
        ExecutionOrder saved = orderRepository.save(order);
        auditLogService.record(actor, "ORDER_OPENED", "EXECUTION_ORDER",
                saved.getOrderId(), cmd.clientOrderId() + "|" + cmd.targetVenue(), now);
        return saved;
    }

    @Transactional
    public ExecutionFill recordFill(String orderId, String venue, BigDecimal fillQty, BigDecimal fillPrice, String actor) {
        ExecutionOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order: " + orderId));
        tenantAccessService.assertCanAccessAccount(actor, order.getAccountId());
        BigDecimal qty = DecimalRules.scaleQuantity(DecimalRules.requirePositive(fillQty, "fillQty"), "fillQty");
        BigDecimal px = DecimalRules.scalePrice(DecimalRules.requirePositive(fillPrice, "fillPrice"), "fillPrice");

        double shortfallBps = computeImplementationShortfallBps(order.getSide(), order.getDecisionPrice(), px);
        order.applyFill(qty, px);
        orderRepository.save(order);

        Instant now = Instant.now();
        ExecutionFill fill = fillRepository.save(new ExecutionFill(
                UUID.randomUUID().toString(),
                orderId,
                venue,
                qty,
                px,
                shortfallBps,
                new BitemporalTimestamp(now, now)));

        tradeIngestionService.recordTrade(
                new TradeIngestionService.RecordTradeCommand(
                        "TRD-" + fill.getFillId(),
                        order.getAccountId(),
                        order.getInstrumentId(),
                        venue,
                        order.getSide(),
                        qty,
                        px,
                        now,
                        "EXECUTION_" + venue,
                        null),
                "FILL-" + fill.getFillId(),
                null,
                actor);

        auditLogService.record(actor, "ORDER_FILL_RECORDED", "EXECUTION_FILL",
                fill.getFillId(), "order=" + orderId + "|shortfallBps=" + shortfallBps, now);
        return fill;
    }

    @Transactional
    public ExecutionOrder cancelOrder(String orderId, String reason, String actor) {
        ExecutionOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order: " + orderId));
        tenantAccessService.assertCanAccessAccount(actor, order.getAccountId());
        order.transitionTo(OrderState.CANCELLED);
        ExecutionOrder saved = orderRepository.save(order);
        auditLogService.record(actor, "ORDER_CANCELLED", "EXECUTION_ORDER", orderId, reason, Instant.now());
        return saved;
    }

    @Transactional
    public ExecutionOrder replaceOrder(
            String orderId, BigDecimal newQuantity, BigDecimal newLimitPrice, BigDecimal referencePrice, String actor) {
        ExecutionOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order: " + orderId));
        tenantAccessService.assertCanAccessAccount(actor, order.getAccountId());
        BigDecimal qty = DecimalRules.scaleQuantity(DecimalRules.requirePositive(newQuantity, "newQuantity"), "newQuantity");
        BigDecimal px = DecimalRules.scalePrice(DecimalRules.requirePositive(newLimitPrice, "newLimitPrice"), "newLimitPrice");

        var check = preTradeControls.validate(
                order.getClientOrderId() + "-RPL-" + UUID.randomUUID().toString().substring(0, 6),
                qty, px, referencePrice, BigDecimal.ZERO);
        if (!check.passed()) {
            throw new IllegalArgumentException("Replace rejected by pre-trade controls: " + check.reason());
        }
        order.replace(qty, px);
        ExecutionOrder saved = orderRepository.save(order);
        auditLogService.record(actor, "ORDER_REPLACED", "EXECUTION_ORDER", orderId,
                "qty=" + qty + "|px=" + px, Instant.now());
        return saved;
    }

    @Transactional
    public int activateKillSwitchAndCancelOpenOrders(String actor, String reason) {
        tenantAccessService.requireUser(actor);
        killSwitchService.activateKillSwitch();
        List<ExecutionOrder> openOrders = orderRepository.findByStateIn(
                List.of(OrderState.PENDING_NEW, OrderState.OPEN, OrderState.PARTIALLY_FILLED));
        for (ExecutionOrder order : openOrders) {
            order.transitionTo(OrderState.CANCELLED);
            orderRepository.save(order);
        }
        auditLogService.record(actor, "KILL_SWITCH_ACTIVATED", "EXECUTION", "GLOBAL",
                reason + "|cancelled=" + openOrders.size(), Instant.now());
        return openOrders.size();
    }

    public static boolean isRiskReducing(Side side, BigDecimal orderQty, BigDecimal currentPositionQty) {
        BigDecimal pos = currentPositionQty != null ? currentPositionQty : BigDecimal.ZERO;
        BigDecimal signedOrder = side == Side.BUY ? orderQty : orderQty.negate();
        BigDecimal newPos = pos.add(signedOrder);
        return newPos.abs().compareTo(pos.abs()) < 0;
    }

    public static double computeImplementationShortfallBps(Side side, BigDecimal decisionPrice, BigDecimal fillPrice) {
        double d = decisionPrice.doubleValue();
        double f = fillPrice.doubleValue();
        double raw = side == Side.BUY ? (f - d) / d : (d - f) / d;
        return raw * 10_000.0;
    }

    public record SubmitOrderCommand(
            String clientOrderId,
            String accountId,
            String instrumentId,
            Side side,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal decisionPrice,
            BigDecimal referencePrice,
            BigDecimal currentPositionQty,
            ExecutionStrategy strategy,
            String targetVenue) {
    }
}
