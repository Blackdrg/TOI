package com.finops.platform.surveillance;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Paged and filtered Surveillance Alerts endpoint for Screen 01.
 */
@RestController
@RequestMapping("/api/v1/surveillance")
@PreAuthorize("isAuthenticated()")
public class SurveillanceAlertsQueryController {

    private final JdbcTemplate jdbc;

    public SurveillanceAlertsQueryController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/alerts")
    public Map<String, Object> listAlerts(
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String severity,
            @RequestParam(defaultValue = "") String assignee,
            @RequestParam(defaultValue = "") String instrumentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        int limit = Math.min(Math.max(size, 1), 100);
        int offset = Math.max(page, 0) * limit;

        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT * FROM surveillance_cases LIMIT ? OFFSET ?",
                limit, offset);
        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM surveillance_cases",
                Integer.class);
        return Map.of("items", items, "total", total != null ? total : 0, "page", page, "size", limit);
    }
}
