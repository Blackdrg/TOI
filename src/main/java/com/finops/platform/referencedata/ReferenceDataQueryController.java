package com.finops.platform.referencedata;

import com.finops.platform.security.PlatformUser;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Paged and filtered query endpoints for Phase 2 data foundation tables.
 */
@RestController
@RequestMapping("/api/v1/data")
@org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
public class ReferenceDataQueryController {

    private final JdbcTemplate jdbc;

    public ReferenceDataQueryController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/instruments")
    public Map<String, Object> listInstruments(
            @RequestParam(defaultValue = "") String sector,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        int limit = Math.min(Math.max(size, 1), 200);
        int offset = Math.max(page, 0) * limit;
        List<Map<String, Object>> items = sector.isBlank()
                ? jdbc.queryForList("SELECT * FROM instrument_master ORDER BY symbol LIMIT ? OFFSET ?", limit, offset)
                : jdbc.queryForList("SELECT * FROM instrument_master WHERE sector = ? ORDER BY symbol LIMIT ? OFFSET ?", sector, limit, offset);
        Integer total = sector.isBlank()
                ? jdbc.queryForObject("SELECT COUNT(*) FROM instrument_master", Integer.class)
                : jdbc.queryForObject("SELECT COUNT(*) FROM instrument_master WHERE sector = ?", Integer.class, sector);
        return Map.of("items", items, "total", total != null ? total : 0, "page", page, "size", limit);
    }

    @GetMapping("/funds")
    public List<Map<String, Object>> listFunds(@AuthenticationPrincipal PlatformUser user) {
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        if ("ALL".equalsIgnoreCase(tenantId)) {
            return jdbc.queryForList("SELECT * FROM portfolio_funds ORDER BY fund_id");
        }
        return jdbc.queryForList("SELECT * FROM portfolio_funds WHERE tenant_id = ? ORDER BY fund_id", tenantId);
    }

    @GetMapping("/snapshots")
    public List<Map<String, Object>> listSnapshots(
            @AuthenticationPrincipal PlatformUser user,
            @RequestParam(defaultValue = "FUND-CORE") String fundId) {
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        if ("ALL".equalsIgnoreCase(tenantId)) {
            return jdbc.queryForList(
                    "SELECT * FROM portfolio_daily_snapshots WHERE fund_id = ? ORDER BY snapshot_date ASC",
                    fundId);
        }
        return jdbc.queryForList(
                "SELECT s.* FROM portfolio_daily_snapshots s JOIN portfolio_funds f ON s.fund_id = f.fund_id WHERE s.fund_id = ? AND f.tenant_id = ? ORDER BY s.snapshot_date ASC",
                fundId, tenantId);
    }

    @GetMapping("/watchlists")
    public List<Map<String, Object>> listWatchlists(@AuthenticationPrincipal PlatformUser user) {
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        if ("ALL".equalsIgnoreCase(tenantId)) {
            return jdbc.queryForList("SELECT * FROM watchlists ORDER BY id");
        }
        return jdbc.queryForList("SELECT * FROM watchlists WHERE tenant_id = ? ORDER BY id", tenantId);
    }

    @GetMapping("/tickets")
    public List<Map<String, Object>> listTickets(
            @AuthenticationPrincipal PlatformUser user,
            @RequestParam(defaultValue = "") String status) {
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        if ("ALL".equalsIgnoreCase(tenantId)) {
            return status.isBlank()
                    ? jdbc.queryForList("SELECT * FROM workflow_tickets ORDER BY created_at DESC")
                    : jdbc.queryForList("SELECT * FROM workflow_tickets WHERE status = ? ORDER BY created_at DESC", status);
        }
        return status.isBlank()
                ? jdbc.queryForList("SELECT * FROM workflow_tickets WHERE tenant_id = ? ORDER BY created_at DESC", tenantId)
                : jdbc.queryForList("SELECT * FROM workflow_tickets WHERE tenant_id = ? AND status = ? ORDER BY created_at DESC", tenantId, status);
    }

    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements(@AuthenticationPrincipal PlatformUser user) {
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        if ("ALL".equalsIgnoreCase(tenantId)) {
            return jdbc.queryForList("SELECT * FROM workflow_agreements ORDER BY agreement_id");
        }
        return jdbc.queryForList("SELECT * FROM workflow_agreements WHERE tenant_id = ? ORDER BY agreement_id", tenantId);
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> listNotifications(@AuthenticationPrincipal PlatformUser user) {
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        if ("ALL".equalsIgnoreCase(tenantId)) {
            return jdbc.queryForList("SELECT * FROM workflow_notifications ORDER BY created_at DESC");
        }
        return jdbc.queryForList("SELECT * FROM workflow_notifications WHERE tenant_id = ? ORDER BY created_at DESC", tenantId);
    }
}
