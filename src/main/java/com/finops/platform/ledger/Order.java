package com.finops.platform.ledger;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @Column(name = "order_id", nullable = false, updatable = false, length = 64)
    private String orderId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, updatable = false, length = 8)
    private Side side;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal quantity;

    @Column(name = "limit_price", precision = 24, scale = 8, updatable = false)
    private BigDecimal limitPrice;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected Order() {
    }

    public Order(
            String orderId,
            String accountId,
            String instrumentId,
            Side side,
            BigDecimal quantity,
            BigDecimal limitPrice,
            BitemporalTimestamp timestamp) {
        this.orderId = orderId;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.side = side;
        this.quantity = quantity;
        this.limitPrice = limitPrice;
        this.timestamp = timestamp;
    }

    public String getOrderId() {
        return orderId;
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

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
