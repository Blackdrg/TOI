package com.finops.platform.security;

import com.finops.platform.common.BitemporalTimestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "platform_users")
public class PlatformUser {

    @Id
    @Column(name = "username", nullable = false, updatable = false, length = 128)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "roles", nullable = false, length = 256)
    private String roles;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "mfa_secret_encrypted", length = 512)
    private String mfaSecretEncrypted;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "password_change_required", nullable = false)
    private boolean passwordChangeRequired;

    @Column(name = "mfa_secret_shown", nullable = false)
    private boolean mfaSecretShown = true;

    @Column(name = "mfa_failure_count", nullable = false)
    private int mfaFailureCount = 0;

    @Column(name = "mfa_locked_until")
    private java.time.Instant mfaLockedUntil;

    @Column(name = "last_totp_step")
    private Long lastTotpStep;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Embedded
    private BitemporalTimestamp timestamp;

    protected PlatformUser() {
    }

    public PlatformUser(
            String username,
            String passwordHash,
            String roles,
            String tenantId,
            boolean enabled,
            BitemporalTimestamp timestamp) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.roles = roles;
        this.tenantId = tenantId;
        this.mfaEnabled = false;
        this.enabled = enabled;
        this.timestamp = timestamp;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getRoles() {
        return roles;
    }

    public String getTenantId() {
        return tenantId;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public String getMfaSecretEncrypted() {
        return mfaSecretEncrypted;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Long getVersion() {
        return version;
    }

    public BitemporalTimestamp getTimestamp() {
        return timestamp;
    }

    public void configureMfa(String encryptedSecret) {
        this.mfaSecretEncrypted = encryptedSecret;
        this.mfaEnabled = true;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isPasswordChangeRequired() {
        return passwordChangeRequired;
    }

    public void setPasswordChangeRequired(boolean passwordChangeRequired) {
        this.passwordChangeRequired = passwordChangeRequired;
    }

    public boolean isMfaSecretShown() {
        return mfaSecretShown;
    }

    public void setMfaSecretShown(boolean mfaSecretShown) {
        this.mfaSecretShown = mfaSecretShown;
    }

    public void updatePasswordHash(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.passwordChangeRequired = false;
    }

    public int getMfaFailureCount() {
        return mfaFailureCount;
    }

    public void setMfaFailureCount(int mfaFailureCount) {
        this.mfaFailureCount = mfaFailureCount;
    }

    public java.time.Instant getMfaLockedUntil() {
        return mfaLockedUntil;
    }

    public void setMfaLockedUntil(java.time.Instant mfaLockedUntil) {
        this.mfaLockedUntil = mfaLockedUntil;
    }

    public Long getLastTotpStep() {
        return lastTotpStep;
    }

    public void setLastTotpStep(Long lastTotpStep) {
        this.lastTotpStep = lastTotpStep;
    }
}
