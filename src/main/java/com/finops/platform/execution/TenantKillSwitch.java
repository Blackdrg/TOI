package com.finops.platform.execution;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "tenant_kill_switches")
public class TenantKillSwitch {

    @Id
    @Column(name = "tenant_id", nullable = false, updatable = false, length = 64)
    private String tenantId;

    @Column(name = "kill_switch_active", nullable = false)
    private boolean killSwitchActive;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantKillSwitch() {
    }

    public TenantKillSwitch(String tenantId, boolean killSwitchActive, String updatedBy, Instant updatedAt) {
        this.tenantId = tenantId;
        this.killSwitchActive = killSwitchActive;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public String getTenantId() {
        return tenantId;
    }

    public boolean isKillSwitchActive() {
        return killSwitchActive;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setKillSwitchActive(boolean killSwitchActive, String updatedBy) {
        this.killSwitchActive = killSwitchActive;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }
}
