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
@Table(name = "executions")
public class Execution {

    @Id
    @Column(name = "execution_id", nullable = false, updatable = false, length = 64)
    private String executionId;

    @Column(name = "order_id", nullable = false, updatable = false, length = 64)
    private String orderId;

    @Column(name = "venue", nullable = false, updatable = false, length = 32)
    private String venue;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, updatable = false, length = 8)
    private Side side;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal quantity;

    @Column(name = "price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal price;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected Execution() {
    }

    public Execution(
            String executionId,
            String orderId,
            String venue,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            BitemporalTimestamp timestamp) {
        this.executionId = executionId;
        this.orderId = orderId;
        this.venue = venue;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.timestamp = timestamp;
    }

    public String getExecutionId() {
        return executionId;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getVenue() {
        return venue;
    }

    public Side getSide() {
        return side;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
