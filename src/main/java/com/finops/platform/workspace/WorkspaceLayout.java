package com.finops.platform.workspace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Persists a user's 4-panel terminal layout, Launchpad boards, theme, and density scoped by tenant.
 */
@Entity
@Table(name = "workspace_layouts")
public class WorkspaceLayout {

    @Id
    private String id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "layout_mode", nullable = false)
    private String layoutMode;

    @Column(name = "theme", nullable = false)
    private String theme;

    @Column(name = "density", nullable = false)
    private String density;

    @Column(name = "panels_json", nullable = false, columnDefinition = "TEXT")
    private String panelsJson;

    @Column(name = "launchpad_json", nullable = false, columnDefinition = "TEXT")
    private String launchpadJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkspaceLayout() {}

    public WorkspaceLayout(String id, String tenantId, String username, String layoutMode,
                           String theme, String density, String panelsJson, String launchpadJson, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.username = username;
        this.layoutMode = layoutMode;
        this.theme = theme;
        this.density = density;
        this.panelsJson = panelsJson;
        this.launchpadJson = launchpadJson;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getUsername() { return username; }
    public String getLayoutMode() { return layoutMode; }
    public String getTheme() { return theme; }
    public String getDensity() { return density; }
    public String getPanelsJson() { return panelsJson; }
    public String getLaunchpadJson() { return launchpadJson; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(String layoutMode, String theme, String density, String panelsJson, String launchpadJson, Instant updatedAt) {
        this.layoutMode = layoutMode;
        this.theme = theme;
        this.density = density;
        this.panelsJson = panelsJson;
        this.launchpadJson = launchpadJson;
        this.updatedAt = updatedAt;
    }
}
