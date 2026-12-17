package com.finops.platform.reconciliation;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "reconciliation_exceptions")
public class ReconciliationException {

    @Id
    @Column(name = "exception_id", nullable = false, updatable = false, length = 64)
    private String exceptionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "break_type", nullable = false, updatable = false, length = 32)
    private BreakType breakType;

    @Column(name = "internal_trade_id", updatable = false, length = 64)
    private String internalTradeId;

    @Column(name = "external_confirmation_id", updatable = false, length = 64)
    private String externalConfirmationId;

    @Column(name = "owner", nullable = false, length = 128)
    private String owner;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId = "TENANT-1";

    @Column(name = "sla_deadline", nullable = false)
    private Instant slaDeadline;

    @Column(name = "escalation_level", nullable = false)
    private int escalationLevel;

    @Column(name = "fail_probability", nullable = false, updatable = false)
    private double failProbability;

    @Column(name = "fail_reasons", nullable = false, updatable = false, length = 1024)
    private String failReasons;

    @Column(name = "estimated_penalty", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal estimatedPenalty;

    @Column(name = "financing_cost", nullable = false, precision = 24, scale = 4, updatable = false)
    private BigDecimal financingCost;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "suggested_fix", nullable = false, updatable = false, length = 512)
    private String suggestedFix;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private ExceptionStatus status;

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "approval_note", length = 512)
    private String approvalNote;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected ReconciliationException() {
    }

    public ReconciliationException(
            String exceptionId,
            BreakType breakType,
            String internalTradeId,
            String externalConfirmationId,
            String owner,
            Instant slaDeadline,
            double failProbability,
            String failReasons,
            BigDecimal estimatedPenalty,
            BigDecimal financingCost,
            String currency,
            String suggestedFix,
            BitemporalTimestamp timestamp) {
        this.exceptionId = exceptionId;
        this.breakType = breakType;
        this.internalTradeId = internalTradeId;
        this.externalConfirmationId = externalConfirmationId;
        this.owner = owner;
        this.slaDeadline = slaDeadline;
        this.escalationLevel = 0;
        this.failProbability = failProbability;
        this.failReasons = failReasons;
        this.estimatedPenalty = estimatedPenalty;
        this.financingCost = financingCost;
        this.currency = currency;
        this.suggestedFix = suggestedFix;
        this.status = ExceptionStatus.OPEN;
        this.timestamp = timestamp;
    }

    public String getExceptionId() {
        return exceptionId;
    }

    public BreakType getBreakType() {
        return breakType;
    }

    public String getInternalTradeId() {
        return internalTradeId;
    }

    public String getExternalConfirmationId() {
        return externalConfirmationId;
    }

    public String getOwner() {
        return owner;
    }

    public Instant getSlaDeadline() {
        return slaDeadline;
    }

    public int getEscalationLevel() {
        return escalationLevel;
    }

    public double getFailProbability() {
        return failProbability;
    }

    public String getFailReasons() {
        return failReasons;
    }

    public BigDecimal getEstimatedPenalty() {
        return estimatedPenalty;
    }

    public BigDecimal getFinancingCost() {
        return financingCost;
    }

    public String getCurrency() {
        return currency;
    }

    public String getSuggestedFix() {
        return suggestedFix;
    }

    public ExceptionStatus getStatus() {
        return status;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public String getApprovalNote() {
        return approvalNote;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void escalate(String newOwner) {
        this.escalationLevel++;
        this.owner = newOwner;
        this.status = ExceptionStatus.ESCALATED;
    }

    public void approveFix(String approver, String note) {
        this.approvedBy = approver;
        this.approvalNote = note;
        this.status = ExceptionStatus.APPROVED_FIX;
    }

    public void rejectFix(String approver, String note) {
        this.approvedBy = approver;
        this.approvalNote = note;
        this.status = ExceptionStatus.REJECTED;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }
}
