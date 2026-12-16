package com.finops.platform.surveillance;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.ledger.Side;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "surveillance_order_events")
public class SurveillanceOrderEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seq_id", nullable = false, updatable = false)
    private Long seqId;

    @Column(name = "order_id", nullable = false, updatable = false, length = 64)
    private String orderId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "trader_id", nullable = false, updatable = false, length = 64)
    private String traderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, updatable = false, length = 8)
    private Side side;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal quantity;

    @Column(name = "price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal price;

    @Column(name = "event_type", nullable = false, updatable = false, length = 16)
    private String eventType;

    @Column(name = "is_client_order", nullable = false, updatable = false)
    private boolean clientOrder;

    @Column(name = "processed", nullable = false)
    private boolean processed;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected SurveillanceOrderEvent() {
    }

    public SurveillanceOrderEvent(
            String orderId,
            String accountId,
            String instrumentId,
            String traderId,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            String eventType,
            boolean clientOrder,
            BitemporalTimestamp timestamp) {
        this.orderId = orderId;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.traderId = traderId;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.eventType = eventType;
        this.clientOrder = clientOrder;
        this.processed = false;
        this.timestamp = timestamp;
    }

    public SurveillanceDetector.OrderEvent toDetectorEvent() {
        return new SurveillanceDetector.OrderEvent(
                orderId, accountId, instrumentId, traderId, side, quantity, price,
                eventType, clientOrder, timestamp.getEventTime());
    }

    public Long getSeqId() {
        return seqId;
    }

    public boolean isProcessed() {
        return processed;
    }

    public void markProcessed() {
        this.processed = true;
    }
}
