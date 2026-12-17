package com.finops.platform.workspace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Stores per-user terminal command-line history scoped by tenant.
 */
@Entity
@Table(name = "user_command_history")
public class UserCommandHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "command_text", nullable = false)
    private String commandText;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    protected UserCommandHistory() {}

    public UserCommandHistory(String tenantId, String username, String commandText, Instant executedAt) {
        this.tenantId = tenantId;
        this.username = username;
        this.commandText = commandText;
        this.executedAt = executedAt;
    }

    public Long getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getUsername() { return username; }
    public String getCommandText() { return commandText; }
    public Instant getExecutedAt() { return executedAt; }
}
