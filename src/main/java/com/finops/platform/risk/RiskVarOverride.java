package com.finops.platform.risk;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "risk_var_overrides")
public class RiskVarOverride {

    @Id
    @Column(name = "override_id", nullable = false, updatable = false, length = 64)
    private String overrideId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "requested_by", nullable = false, updatable = false, length = 64)
    private String requestedBy;

    @Column(name = "approved_by", nullable = false, updatable = false, length = 64)
    private String approvedBy;

    @Column(name = "reason", nullable = false, updatable = false, length = 500)
    private String reason;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected RiskVarOverride() {
    }

    public RiskVarOverride(
            String overrideId,
            String accountId,
            String requestedBy,
            String approvedBy,
            String reason,
            Instant expiresAt,
            BitemporalTimestamp timestamp) {
        this.overrideId = overrideId;
        this.accountId = accountId;
        this.requestedBy = requestedBy;
        this.approvedBy = approvedBy;
        this.reason = reason;
        this.expiresAt = expiresAt;
        this.timestamp = timestamp;
    }

    public String getOverrideId() {
        return overrideId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public String getReason() {
        return reason;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }
}
