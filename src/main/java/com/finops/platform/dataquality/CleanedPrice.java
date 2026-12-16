package com.finops.platform.dataquality;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Cleaned price record preserving both unadjusted and corporate-action-adjusted prices.
 */
@Entity
@Table(name = "cleaned_prices")
public class CleanedPrice {

    @Id
    @Column(name = "price_id", nullable = false, updatable = false, length = 64)
    private String priceId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "source", nullable = false, updatable = false, length = 64)
    private String source;

    @Column(name = "unadjusted_price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal unadjustedPrice;

    @Column(name = "adjusted_price", nullable = false, precision = 24, scale = 8, updatable = false)
    private BigDecimal adjustedPrice;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "mad_z_score", updatable = false)
    private Double madZScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality_flag", nullable = false, updatable = false, length = 32)
    private QualityFlag qualityFlag;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected CleanedPrice() {
    }

    public CleanedPrice(
            String priceId,
            String instrumentId,
            String source,
            BigDecimal unadjustedPrice,
            BigDecimal adjustedPrice,
            String currency,
            Double madZScore,
            QualityFlag qualityFlag,
            BitemporalTimestamp timestamp) {
        this.priceId = priceId;
        this.instrumentId = instrumentId;
        this.source = source;
        this.unadjustedPrice = unadjustedPrice;
        this.adjustedPrice = adjustedPrice;
        this.currency = currency;
        this.madZScore = madZScore;
        this.qualityFlag = qualityFlag;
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

    public BigDecimal getUnadjustedPrice() {
        return unadjustedPrice;
    }

    public BigDecimal getAdjustedPrice() {
        return adjustedPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public Double getMadZScore() {
        return madZScore;
    }

    public QualityFlag getQualityFlag() {
        return qualityFlag;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
