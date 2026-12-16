package com.finops.platform.referencedata;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "prices")
public class PriceTick {

    @Id
    @Column(name = "price_id", nullable = false, updatable = false, length = 64)
    private String priceId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "source", nullable = false, updatable = false, length = 64)
    private String source;

    @Column(name = "price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal price;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected PriceTick() {
    }

    public PriceTick(
            String priceId,
            String instrumentId,
            String source,
            BigDecimal price,
            String currency,
            BitemporalTimestamp timestamp) {
        this.priceId = priceId;
        this.instrumentId = instrumentId;
        this.source = source;
        this.price = price;
        this.currency = currency;
        this.timestamp = timestamp;
    }

    public String getPriceId() {
        return priceId;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public String getSource() {
        return source;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
