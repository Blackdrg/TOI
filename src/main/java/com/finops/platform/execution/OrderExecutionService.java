package com.finops.platform.execution;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.ledger.LedgerReplayService;
import com.finops.platform.ledger.PositionView;
import com.finops.platform.ledger.Side;
import com.finops.platform.ledger.Trade;
import com.finops.platform.ledger.TradeIngestionService;
import com.finops.platform.ledger.TradeRepository;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.risk.RiskManagementService;
import com.finops.platform.security.TenantAccessService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
    private final LedgerReplayService ledgerReplayService;
    private final TradeRepository tradeRepository;
    private final AccountRepository accountRepository;
    private final ConcurrentHashMap<String, Object> accountLocks = new ConcurrentHashMap<>();

    public OrderExecutionService(
            ExecutionOrderRepository orderRepository,
            ExecutionFillRepository fillRepository,
            PreTradeControlService preTradeControls,
            KillSwitchService killSwitchService,
            TradeIngestionService tradeIngestionService,
            AuditLogService auditLogService,
            TenantAccessService tenantAccessService,
            RiskManagementService riskManagementService,
            LedgerReplayService ledgerReplayService,
            TradeRepository tradeRepository,
            AccountRepository accountRepository) {
        this.orderRepository = orderRepository;
        this.fillRepository = fillRepository;
        this.preTradeControls = preTradeControls;
        this.killSwitchService = killSwitchService;
        this.tradeIngestionService = tradeIngestionService;
        this.auditLogService = auditLogService;
        this.tenantAccessService = tenantAccessService;
        this.riskManagementService = riskManagementService;
        this.ledgerReplayService = ledgerReplayService;
        this.tradeRepository = tradeRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public ExecutionOrder submitOrder(SubmitOrderCommand cmd, String actor) {
        tenantAccessService.assertCanAccessAccount(actor, cmd.accountId());
        Object lock = accountLocks.computeIfAbsent(cmd.accountId(), k -> new Object());
        synchronized (lock) {
            accountRepository.findByIdForUpdate(cmd.accountId());
            return submitOrderLocked(cmd, actor);
        }
    }

    private ExecutionOrder submitOrderLocked(SubmitOrderCommand cmd, String actor) {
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

        if (riskManagementService.isVarBreachBlocking(cmd.accountId(), now)) {
            String blockReason = evaluateVarBreachBlockReason(cmd, qty, limitPx, now);
            if (blockReason != null) {
                order.reject(blockReason);
                auditLogService.record(actor, "ORDER_REJECTED", "EXECUTION_ORDER", order.getOrderId(), blockReason, now);
                return orderRepository.save(order);
            }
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
        return recordFill(orderId, venue, fillQty, fillPrice, actor, null);
    }

    @Transactional
    public ExecutionFill recordFill(
            String orderId, String venue, BigDecimal fillQty, BigDecimal fillPrice, String actor, String execId) {
        ExecutionOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown order: " + orderId));
        tenantAccessService.assertCanAccessAccount(actor, order.getAccountId());
        if (execId != null && !execId.isBlank()) {
            var existing = fillRepository.findByExecId(execId);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        BigDecimal qty = DecimalRules.scaleQuantity(DecimalRules.requirePositive(fillQty, "fillQty"), "fillQty");
        BigDecimal px = DecimalRules.scalePrice(DecimalRules.requirePositive(fillPrice, "fillPrice"), "fillPrice");

        double shortfallBps = computeImplementationShortfallBps(order.getSide(), order.getDecisionPrice(), px);
        order.applyFill(qty, px);
        orderRepository.save(order);

        Instant now = Instant.now();
        ExecutionFill fillEntity = new ExecutionFill(
                UUID.randomUUID().toString(),
                orderId,
                venue,
                qty,
                px,
                shortfallBps,
                new BitemporalTimestamp(now, now));
        if (execId != null && !execId.isBlank()) {
            fillEntity.setExecId(execId);
        }
        ExecutionFill fill = fillRepository.save(fillEntity);

        String idempotencyKey = (execId != null && !execId.isBlank())
                ? "FIX-EXEC-" + execId
                : "FILL-" + fill.getFillId();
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
                idempotencyKey,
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
        killSwitchService.activateKillSwitch(actor);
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

    private String evaluateVarBreachBlockReason(
            SubmitOrderCommand cmd, BigDecimal orderQty, BigDecimal limitPx, Instant now) {
        Map<String, BigDecimal> ledgerQtyByInst = new HashMap<>();
        Map<String, BigDecimal> priceByInstrument = new HashMap<>();

        List<PositionView> positions = ledgerReplayService.replayAccountPositions(cmd.accountId(), now, now);
        for (PositionView pos : positions) {
            ledgerQtyByInst.put(pos.instrumentId(), pos.netQuantity());
        }
        if (!ledgerQtyByInst.containsKey(cmd.instrumentId()) && cmd.currentPositionQty() != null) {
            ledgerQtyByInst.put(cmd.instrumentId(), cmd.currentPositionQty());
        }
        for (Trade t : tradeRepository.findForAccountBitemporalReplay(cmd.accountId(), now, now)) {
            priceByInstrument.put(t.getInstrumentId(), t.getPrice());
        }

        List<ExecutionOrder> openOrders = orderRepository.findByAccountIdAndStateIn(
                cmd.accountId(), List.of(OrderState.PENDING_NEW, OrderState.OPEN, OrderState.PARTIALLY_FILLED));

        BigDecimal orderPrice = cmd.referencePrice() != null ? cmd.referencePrice() : limitPx;
        priceByInstrument.put(cmd.instrumentId(), orderPrice);
        for (ExecutionOrder open : openOrders) {
            priceByInstrument.putIfAbsent(open.getInstrumentId(), open.getLimitPrice());
        }

        // Check position flips & instrument-level reduction with all open orders included
        Map<String, BigDecimal> fullOpenQtyByInst = new HashMap<>(ledgerQtyByInst);
        for (ExecutionOrder open : openOrders) {
            BigDecimal remaining = open.getQuantity().subtract(open.getFilledQuantity());
            if (remaining.signum() > 0) {
                BigDecimal signed = open.getSide() == Side.BUY ? remaining : remaining.negate();
                fullOpenQtyByInst.merge(open.getInstrumentId(), signed, BigDecimal::add);
            }
        }
        BigDecimal currentInstQty = fullOpenQtyByInst.getOrDefault(cmd.instrumentId(), BigDecimal.ZERO);
        if (currentInstQty.signum() == 0) {
            return "VAR_BREACH_RISK_INCREASING_BLOCKED";
        }
        BigDecimal signedOrder = cmd.side() == Side.BUY ? orderQty : orderQty.negate();
        BigDecimal newInstQty = currentInstQty.add(signedOrder);
        if (newInstQty.signum() != 0 && newInstQty.signum() != currentInstQty.signum()) {
            return "VAR_BREACH_POSITION_FLIP_FORBIDDEN";
        }
        if (newInstQty.abs().compareTo(currentInstQty.abs()) >= 0) {
            return "VAR_BREACH_RISK_INCREASING_BLOCKED";
        }

        // Compute baseline VaR (ledger-only and with open orders) - fail closed if VaR cannot be calculated
        BigDecimal ledgerNet = netMarketValue(ledgerQtyByInst, priceByInstrument);
        BigDecimal fullOpenNet = netMarketValue(fullOpenQtyByInst, priceByInstrument);
        var baselineLedgerOpt = riskManagementService.tryCalculateProjectedVar(cmd.accountId(), ledgerNet.abs());
        var baselineFullOpenOpt = riskManagementService.tryCalculateProjectedVar(cmd.accountId(), fullOpenNet.abs());
        if (baselineLedgerOpt.isEmpty() || baselineFullOpenOpt.isEmpty()) {
            return "VAR_CALCULATION_UNAVAILABLE_BLOCKED";
        }
        BigDecimal maxAllowedVar = baselineLedgerOpt.get().min(baselineFullOpenOpt.get());

        // Evaluate projected VaR across 0% (no open fills), 50% (partial fills), and 100% (full fills) of open orders
        // combined with 50% (partial) and 100% (full) fill of the new order.
        BigDecimal[] openFractions = {BigDecimal.ZERO, new BigDecimal("0.5"), BigDecimal.ONE};
        BigDecimal[] newFractions = {new BigDecimal("0.5"), BigDecimal.ONE};
        for (BigDecimal openFrac : openFractions) {
            for (BigDecimal newFrac : newFractions) {
                Map<String, BigDecimal> scenarioQty = new HashMap<>(ledgerQtyByInst);
                for (ExecutionOrder open : openOrders) {
                    BigDecimal rem = open.getQuantity().subtract(open.getFilledQuantity()).multiply(openFrac);
                    if (rem.signum() > 0) {
                        BigDecimal signed = open.getSide() == Side.BUY ? rem : rem.negate();
                        scenarioQty.merge(open.getInstrumentId(), signed, BigDecimal::add);
                    }
                }
                scenarioQty.merge(cmd.instrumentId(), signedOrder.multiply(newFrac), BigDecimal::add);
                BigDecimal scenarioNet = netMarketValue(scenarioQty, priceByInstrument);
                var projectedOpt = riskManagementService.tryCalculateProjectedVar(
                        cmd.accountId(), scenarioNet.abs());
                if (projectedOpt.isEmpty()) {
                    return "VAR_CALCULATION_UNAVAILABLE_BLOCKED";
                }
                if (projectedOpt.get().compareTo(maxAllowedVar) > 0) {
                    return "VAR_BREACH_PROJECTED_VAR_INCREASED";
                }
            }
        }
        return null;
    }

    private static BigDecimal netMarketValue(
            Map<String, BigDecimal> qtyByInst, Map<String, BigDecimal> priceByInst) {
        BigDecimal net = BigDecimal.ZERO;
        for (var e : qtyByInst.entrySet()) {
            BigDecimal px = priceByInst.getOrDefault(e.getKey(), BigDecimal.ONE);
            net = net.add(e.getValue().multiply(px));
        }
        return net;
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
