package com.finops.platform.workflow;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "approval_requests")
public class ApprovalRequest {

    @Id
    @Column(name = "request_id", nullable = false, updatable = false, length = 64)
    private String requestId;

    @Column(name = "request_type", nullable = false, updatable = false, length = 64)
    private String requestType;

    @Column(name = "entity_id", nullable = false, updatable = false, length = 128)
    private String entityId;

    @Column(name = "payload", nullable = false, updatable = false, length = 2048)
    private String payload;

    @Column(name = "maker", nullable = false, updatable = false, length = 128)
    private String maker;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId = "TENANT-1";

    @Column(name = "checker", length = 128)
    private String checker;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ApprovalStatus status;

    @Column(name = "decision_reason", length = 512)
    private String decisionReason;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected ApprovalRequest() {
    }

    public ApprovalRequest(
            String requestId,
            String requestType,
            String entityId,
            String payload,
            String maker,
            BitemporalTimestamp timestamp) {
        this.requestId = requestId;
        this.requestType = requestType;
        this.entityId = entityId;
        this.payload = payload;
        this.maker = maker;
        this.status = ApprovalStatus.PENDING;
        this.timestamp = timestamp;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getRequestType() {
        return requestType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getPayload() {
        return payload;
    }

    public String getMaker() {
        return maker;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getChecker() {
        return checker;
    }

    public ApprovalStatus getStatus() {
        return status;
    }

    public void markConsumed() {
        if (this.status != ApprovalStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED requests can be consumed");
        }
        this.status = ApprovalStatus.CONSUMED;
    }

    public String getDecisionReason() {
        return decisionReason;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void approve(String checker, String reason, Instant decidedAt) {
        this.checker = checker;
        this.decisionReason = reason;
        this.decidedAt = decidedAt;
        this.status = ApprovalStatus.APPROVED;
    }

    public void reject(String checker, String reason, Instant decidedAt) {
        this.checker = checker;
        this.decisionReason = reason;
        this.decidedAt = decidedAt;
        this.status = ApprovalStatus.REJECTED;
    }
}
