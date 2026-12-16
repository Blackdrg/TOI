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
@Table(name = "surveillance_rule_versions")
public class SurveillanceRuleVersion {

    @Id
    @Column(name = "rule_version_id", nullable = false, updatable = false, length = 64)
    private String ruleVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, updatable = false, length = 32)
    private SurveillanceRuleType ruleType;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @Column(name = "threshold_json", nullable = false, updatable = false, length = 1024)
    private String thresholdJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private RuleStatus status;

    @Column(name = "created_by", nullable = false, updatable = false, length = 128)
    private String createdBy;

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected SurveillanceRuleVersion() {
    }

    public SurveillanceRuleVersion(
            String ruleVersionId,
            SurveillanceRuleType ruleType,
            int versionNumber,
            String thresholdJson,
            String createdBy,
            BitemporalTimestamp timestamp) {
        this.ruleVersionId = ruleVersionId;
        this.ruleType = ruleType;
        this.versionNumber = versionNumber;
        this.thresholdJson = thresholdJson;
        this.status = RuleStatus.DRAFT;
        this.createdBy = createdBy;
        this.timestamp = timestamp;
    }

    public String getRuleVersionId() {
        return ruleVersionId;
    }

    public SurveillanceRuleType getRuleType() {
        return ruleType;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public String getThresholdJson() {
        return thresholdJson;
    }

    public RuleStatus getStatus() {
        return status;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void approve(String approver) {
        if (this.createdBy.equalsIgnoreCase(approver)) {
            throw new IllegalArgumentException("Rule creator and approver must be different users");
        }
        this.approvedBy = approver;
        this.status = RuleStatus.APPROVED;
    }

    public void retire() {
        this.status = RuleStatus.RETIRED;
    }
}
