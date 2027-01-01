package com.finops.platform.surveillance;

import com.finops.platform.security.PlatformUser;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Paged and filtered Surveillance Alerts endpoint for Screen 01.
 */
@RestController
@RequestMapping("/api/v1/surveillance")
@PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'ADMIN')")
public class SurveillanceAlertsQueryController {

    private final JdbcTemplate jdbc;

    public SurveillanceAlertsQueryController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/alerts")
    public Map<String, Object> listAlerts(
            @AuthenticationPrincipal PlatformUser user,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String severity,
            @RequestParam(defaultValue = "") String assignee,
            @RequestParam(defaultValue = "") String instrumentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        int limit = Math.min(Math.max(size, 1), 100);
        int offset = Math.max(page, 0) * limit;
        String tenantId = user != null ? user.getTenantId() : "DEFAULT";
        boolean allTenants = "ALL".equalsIgnoreCase(tenantId);

        StringBuilder where = new StringBuilder(" WHERE 1=1");
        java.util.List<Object> params = new java.util.ArrayList<>();
        if (!allTenants) {
            where.append(" AND tenant_id = ?");
            params.add(tenantId);
        }
        if (!status.isBlank()) {
            where.append(" AND UPPER(status) = UPPER(?)");
            params.add(status);
        }
        if (!severity.isBlank()) {
            where.append(" AND UPPER(severity) = UPPER(?)");
            params.add(severity);
        }
        if (!instrumentType.isBlank()) {
            where.append(" AND UPPER(instrument_id) = UPPER(?)");
            params.add(instrumentType);
        }
        if (!assignee.isBlank()) {
            where.append(" AND UPPER(assignee) = UPPER(?)");
            params.add(assignee);
        }

        java.util.List<Object> queryParams = new java.util.ArrayList<>(params);
        queryParams.add(limit);
        queryParams.add(offset);

        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT * FROM surveillance_cases" + where + " ORDER BY event_time DESC LIMIT ? OFFSET ?",
                queryParams.toArray());
        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM surveillance_cases" + where,
                Integer.class,
                params.toArray());
        return Map.of("items", items, "total", total != null ? total : 0, "page", page, "size", limit);
    }
}
