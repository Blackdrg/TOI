package com.finops.platform.referencedata;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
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
    public List<Map<String, Object>> listFunds() {
        return jdbc.queryForList("SELECT * FROM portfolio_funds ORDER BY fund_id");
    }

    @GetMapping("/snapshots")
    public List<Map<String, Object>> listSnapshots(@RequestParam(defaultValue = "FUND-CORE") String fundId) {
        return jdbc.queryForList(
                "SELECT * FROM portfolio_daily_snapshots WHERE fund_id = ? ORDER BY snapshot_date ASC",
                fundId);
    }

    @GetMapping("/watchlists")
    public List<Map<String, Object>> listWatchlists() {
        return jdbc.queryForList("SELECT * FROM watchlists ORDER BY id");
    }

    @GetMapping("/tickets")
    public List<Map<String, Object>> listTickets(@RequestParam(defaultValue = "") String status) {
        return status.isBlank()
                ? jdbc.queryForList("SELECT * FROM workflow_tickets ORDER BY created_at DESC")
                : jdbc.queryForList("SELECT * FROM workflow_tickets WHERE status = ? ORDER BY created_at DESC", status);
    }

    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements() {
        return jdbc.queryForList("SELECT * FROM workflow_agreements ORDER BY agreement_id");
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> listNotifications() {
        return jdbc.queryForList("SELECT * FROM workflow_notifications ORDER BY created_at DESC");
    }
}
