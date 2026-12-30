package com.finops.platform.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "webhook_registrations")
public class WebhookRegistrationEntity {

    @Id
    @Column(name = "webhook_id", length = 64)
    private String webhookId;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "event_type", nullable = false, length = 128)
    private String eventType;

    @Column(name = "target_url", nullable = false, length = 1024)
    private String targetUrl;

    @Column(name = "signing_secret", nullable = false, length = 256)
    private String signingSecret;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WebhookRegistrationEntity() {}

    public WebhookRegistrationEntity(
            String webhookId,
            String tenantId,
            String eventType,
            String targetUrl,
            String signingSecret,
            String createdBy,
            Instant createdAt) {
        this.webhookId = webhookId;
        this.tenantId = tenantId;
        this.eventType = eventType;
        this.targetUrl = targetUrl;
        this.signingSecret = signingSecret;
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public String getWebhookId() { return webhookId; }
    public String getTenantId() { return tenantId; }
    public String getEventType() { return eventType; }
    public String getTargetUrl() { return targetUrl; }
    public String getSigningSecret() { return signingSecret; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
