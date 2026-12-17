package com.finops.platform.execution;

import com.finops.platform.common.DecimalRules;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Pre-trade risk controls: kill switch / safe mode, duplicate check, price bands, size/value limits, position limits.
 */
@Component
public class PreTradeControlService {

    private static final BigDecimal MAX_ORDER_SIZE = new BigDecimal("100000");
    private static final BigDecimal MAX_ORDER_VALUE = new BigDecimal("10000000");
    private static final BigDecimal MAX_PRICE_BAND_PCT = new BigDecimal("0.05");
    private static final BigDecimal MAX_POSITION_QTY = new BigDecimal("250000");

    private final KillSwitchService killSwitchService;
    private final ExecutionOrderRepository orderRepository;

    public PreTradeControlService(KillSwitchService killSwitchService, ExecutionOrderRepository orderRepository) {
        this.killSwitchService = killSwitchService;
        this.orderRepository = orderRepository;
    }

    public CheckResult validate(
            String clientOrderId,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal referencePrice,
            BigDecimal currentPositionQty) {
        return validate(clientOrderId, null, quantity, limitPrice, referencePrice, currentPositionQty);
    }

    public CheckResult validate(
            String clientOrderId,
            String tenantId,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal referencePrice,
            BigDecimal currentPositionQty) {
        boolean allowed = tenantId != null
                ? killSwitchService.isOrderSubmissionAllowedForTenant(tenantId)
                : killSwitchService.isOrderSubmissionAllowed();
        if (!allowed) {
            return CheckResult.reject("SAFE_MODE_OR_KILL_SWITCH_ACTIVE");
        }
        if (orderRepository.existsByClientOrderId(clientOrderId)) {
            return CheckResult.reject("DUPLICATE_CLIENT_ORDER_ID");
        }
        if (quantity.compareTo(BigDecimal.ZERO) <= 0 || quantity.compareTo(MAX_ORDER_SIZE) > 0) {
            return CheckResult.reject("ORDER_SIZE_LIMIT_EXCEEDED");
        }
        BigDecimal notional = quantity.multiply(limitPrice, DecimalRules.CALC_CONTEXT);
        if (notional.compareTo(MAX_ORDER_VALUE) > 0) {
            return CheckResult.reject("ORDER_VALUE_LIMIT_EXCEEDED");
        }
        if (referencePrice != null && referencePrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal dev = limitPrice.subtract(referencePrice).abs()
                    .divide(referencePrice, DecimalRules.CALC_CONTEXT);
            if (dev.compareTo(MAX_PRICE_BAND_PCT) > 0) {
                return CheckResult.reject("PRICE_BAND_EXCEEDED");
            }
        }
        BigDecimal projectedPos = (currentPositionQty == null ? BigDecimal.ZERO : currentPositionQty).abs().add(quantity);
        if (projectedPos.compareTo(MAX_POSITION_QTY) > 0) {
            return CheckResult.reject("POSITION_LIMIT_EXCEEDED");
        }
        return CheckResult.pass();
    }

    public record CheckResult(boolean passed, String reason) {
        static CheckResult pass() {
            return new CheckResult(true, "OK");
        }

        static CheckResult reject(String reason) {
            return new CheckResult(false, reason);
        }
    }
}
