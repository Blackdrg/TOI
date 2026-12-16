package com.finops.platform.execution;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.ledger.Side;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "execution_orders")
public class ExecutionOrder {

    @Id
    @Column(name = "order_id", nullable = false, updatable = false, length = 64)
    private String orderId;

    @Column(name = "client_order_id", nullable = false, updatable = false, unique = true, length = 64)
    private String clientOrderId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, updatable = false, length = 8)
    private Side side;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "limit_price", nullable = false, precision = 24, scale = 8)
    private BigDecimal limitPrice;

    @Column(name = "decision_price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal decisionPrice;

    @Column(name = "filled_quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal filledQuantity;

    @Column(name = "avg_fill_price", precision = 24, scale = 8)
    private BigDecimal avgFillPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 24)
    private OrderState state;

    @Enumerated(EnumType.STRING)
    @Column(name = "strategy", nullable = false, updatable = false, length = 24)
    private ExecutionStrategy strategy;

    @Column(name = "target_venue", nullable = false, updatable = false, length = 32)
    private String targetVenue;

    @Column(name = "reject_reason", length = 256)
    private String rejectReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected ExecutionOrder() {
    }

    public ExecutionOrder(
            String orderId,
            String clientOrderId,
            String accountId,
            String instrumentId,
            Side side,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BigDecimal decisionPrice,
            ExecutionStrategy strategy,
            String targetVenue,
            BitemporalTimestamp timestamp) {
        this.orderId = orderId;
        this.clientOrderId = clientOrderId;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.side = side;
        this.quantity = quantity;
        this.limitPrice = limitPrice;
        this.decisionPrice = decisionPrice;
        this.filledQuantity = BigDecimal.ZERO.setScale(DecimalRules.QUANTITY_SCALE, DecimalRules.DEFAULT_ROUNDING);
        this.state = OrderState.NEW;
        this.strategy = strategy;
        this.targetVenue = targetVenue;
        this.timestamp = timestamp;
    }

    public void transitionTo(OrderState next) {
        if (!this.state.canTransitionTo(next)) {
            throw new IllegalStateException("Invalid order state transition: " + this.state + " -> " + next);
        }
        this.state = next;
    }

    public void reject(String reason) {
        transitionTo(OrderState.REJECTED);
        this.rejectReason = reason;
    }

    public void applyFill(BigDecimal fillQty, BigDecimal fillPrice) {
        BigDecimal prevNotional = this.avgFillPrice == null
                ? BigDecimal.ZERO
                : this.filledQuantity.multiply(this.avgFillPrice, DecimalRules.CALC_CONTEXT);
        BigDecimal newFilled = this.filledQuantity.add(fillQty);
        if (newFilled.compareTo(this.quantity) > 0) {
            throw new IllegalArgumentException("Overfill rejected: " + newFilled + " > " + this.quantity);
        }
        BigDecimal totalNotional = prevNotional.add(fillQty.multiply(fillPrice, DecimalRules.CALC_CONTEXT));
        this.filledQuantity = DecimalRules.scaleQuantity(newFilled, "filledQuantity");
        this.avgFillPrice = DecimalRules.scalePrice(
                totalNotional.divide(newFilled, DecimalRules.CALC_CONTEXT), "avgFillPrice");
        transitionTo(newFilled.compareTo(this.quantity) == 0 ? OrderState.FILLED : OrderState.PARTIALLY_FILLED);
    }

    public void replace(BigDecimal newQty, BigDecimal newLimitPrice) {
        if (this.state != OrderState.OPEN && this.state != OrderState.PARTIALLY_FILLED) {
            throw new IllegalStateException("Cannot replace order in state: " + this.state);
        }
        if (newQty.compareTo(this.filledQuantity) < 0) {
            throw new IllegalArgumentException("New quantity " + newQty + " cannot be less than filled " + this.filledQuantity);
        }
        this.quantity = DecimalRules.scaleQuantity(newQty, "quantity");
        this.limitPrice = DecimalRules.scalePrice(newLimitPrice, "limitPrice");
        if (this.filledQuantity.compareTo(this.quantity) == 0) {
            transitionTo(OrderState.FILLED);
        }
    }

    public String getOrderId() {
        return orderId;
    }

    public String getClientOrderId() {
        return clientOrderId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public Side getSide() {
        return side;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getLimitPrice() {
        return limitPrice;
    }

    public BigDecimal getDecisionPrice() {
        return decisionPrice;
    }

    public BigDecimal getFilledQuantity() {
        return filledQuantity;
    }

    public BigDecimal getAvgFillPrice() {
        return avgFillPrice;
    }

    public OrderState getState() {
        return state;
    }

    public ExecutionStrategy getStrategy() {
        return strategy;
    }

    public String getTargetVenue() {
        return targetVenue;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
