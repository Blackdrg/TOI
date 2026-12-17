package com.finops.platform.execution;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "execution_fills")
public class ExecutionFill {

    @Id
    @Column(name = "fill_id", nullable = false, updatable = false, length = 64)
    private String fillId;

    @Column(name = "order_id", nullable = false, updatable = false, length = 64)
    private String orderId;

    @Column(name = "venue", nullable = false, updatable = false, length = 32)
    private String venue;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal quantity;

    @Column(name = "price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal price;

    @Column(name = "implementation_shortfall_bps", nullable = false, updatable = false)
    private double implementationShortfallBps;

    @Column(name = "exec_id", length = 128, updatable = false)
    private String execId;

    @Column(name = "session_id", length = 128, updatable = false)
    private String sessionId;

    @Column(name = "trade_date", updatable = false)
    private LocalDate tradeDate;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected ExecutionFill() {
    }

    public ExecutionFill(
            String fillId,
            String orderId,
            String venue,
            BigDecimal quantity,
            BigDecimal price,
            double implementationShortfallBps,
            BitemporalTimestamp timestamp) {
        this.fillId = fillId;
        this.orderId = orderId;
        this.venue = venue;
        this.quantity = quantity;
        this.price = price;
        this.implementationShortfallBps = implementationShortfallBps;
        this.timestamp = timestamp;
    }

    public String getFillId() {
        return fillId;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getVenue() {
        return venue;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public double getImplementationShortfallBps() {
        return implementationShortfallBps;
    }

    public String getExecId() {
        return execId;
    }

    public void setExecId(String execId) {
        this.execId = execId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public LocalDate getTradeDate() {
        return tradeDate;
    }

    public void setTradeDate(LocalDate tradeDate) {
        this.tradeDate = tradeDate;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
