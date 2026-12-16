package com.finops.platform.surveillance;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "surveillance_cases")
public class SurveillanceCase {

    @Id
    @Column(name = "case_id", nullable = false, updatable = false, length = 64)
    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, updatable = false, length = 32)
    private SurveillanceRuleType alertType;

    @Column(name = "rule_version_id", nullable = false, updatable = false, length = 64)
    private String ruleVersionId;

    @Column(name = "account_id", nullable = false, updatable = false, length = 64)
    private String accountId;

    @Column(name = "instrument_id", nullable = false, updatable = false, length = 64)
    private String instrumentId;

    @Column(name = "trader_id", updatable = false, length = 64)
    private String traderId;

    @Column(name = "severity", nullable = false, updatable = false, length = 16)
    private String severity;

    @Column(name = "evidence_json", nullable = false, updatable = false, length = 4000)
    private String evidenceJson;

    @Column(name = "order_replay_json", nullable = false, updatable = false, length = 4000)
    private String orderReplayJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CaseStatus status;

    @Column(name = "true_positive")
    private Boolean truePositive;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "decided_by", length = 128)
    private String decidedBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected SurveillanceCase() {
    }

    public SurveillanceCase(
            String caseId,
            SurveillanceRuleType alertType,
            String ruleVersionId,
            String accountId,
            String instrumentId,
            String traderId,
            String severity,
            String evidenceJson,
            String orderReplayJson,
            BitemporalTimestamp timestamp) {
        this.caseId = caseId;
        this.alertType = alertType;
        this.ruleVersionId = ruleVersionId;
        this.accountId = accountId;
        this.instrumentId = instrumentId;
        this.traderId = traderId;
        this.severity = severity;
        this.evidenceJson = evidenceJson;
        this.orderReplayJson = orderReplayJson;
        this.status = CaseStatus.OPEN;
        this.timestamp = timestamp;
    }

    public String getCaseId() {
        return caseId;
    }

    public SurveillanceRuleType getAlertType() {
        return alertType;
    }

    public String getRuleVersionId() {
        return ruleVersionId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getInstrumentId() {
        return instrumentId;
    }

    public String getTraderId() {
        return traderId;
    }

    public String getSeverity() {
        return severity;
    }

    public String getEvidenceJson() {
        return evidenceJson;
    }

    public String getOrderReplayJson() {
        return orderReplayJson;
    }

    public CaseStatus getStatus() {
        return status;
    }

    public Boolean getTruePositive() {
        return truePositive;
    }

    public String getNotes() {
        return notes;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void decide(CaseStatus newStatus, boolean truePositive, String notes, String decidedBy) {
        this.status = newStatus;
        this.truePositive = truePositive;
        this.notes = notes;
        this.decidedBy = decidedBy;
    }
}
