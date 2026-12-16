package com.finops.platform.reconciliation;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reconciliation_matches")
public class ReconciliationMatch {

    @Id
    @Column(name = "match_id", nullable = false, updatable = false, length = 64)
    private String matchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_layer", nullable = false, updatable = false, length = 24)
    private MatchLayer matchLayer;

    @Column(name = "internal_trade_ids", nullable = false, updatable = false, length = 1024)
    private String internalTradeIds;

    @Column(name = "external_confirmation_ids", nullable = false, updatable = false, length = 1024)
    private String externalConfirmationIds;

    @Column(name = "score", nullable = false, updatable = false)
    private double score;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected ReconciliationMatch() {
    }

    public ReconciliationMatch(
            String matchId,
            MatchLayer matchLayer,
            String internalTradeIds,
            String externalConfirmationIds,
            double score,
            BitemporalTimestamp timestamp) {
        this.matchId = matchId;
        this.matchLayer = matchLayer;
        this.internalTradeIds = internalTradeIds;
        this.externalConfirmationIds = externalConfirmationIds;
        this.score = score;
        this.timestamp = timestamp;
    }

    public String getMatchId() {
        return matchId;
    }

    public MatchLayer getMatchLayer() {
        return matchLayer;
    }

    public String getInternalTradeIds() {
        return internalTradeIds;
    }

    public String getExternalConfirmationIds() {
        return externalConfirmationIds;
    }

    public double getScore() {
        return score;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
