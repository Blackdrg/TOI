package com.finops.platform.security;

import com.finops.platform.audit.AuditLogService;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Commercial self-service tenant provisioning and usage metering / billing hooks.
 */
@RestController
@RequestMapping("/api/v1/tenants")
public class TenantProvisioningController {

    private final UserManagementService userManagementService;
    private final PlatformUserRepository userRepository;
    private final AuditLogService auditLogService;

    public TenantProvisioningController(
            UserManagementService userManagementService,
            PlatformUserRepository userRepository,
            AuditLogService auditLogService) {
        this.userManagementService = userManagementService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @PostMapping("/provision")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> provisionTenant(
            @RequestBody ProvisionTenantRequest request,
            Authentication authentication) {
        if (request == null || request.tenantId() == null || request.tenantId().isBlank()
                || request.adminUsername() == null || request.adminUsername().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "tenantId and adminUsername are required"));
        }
        String tenantId = request.tenantId().trim().toUpperCase();
        String tier = request.subscriptionTier() == null ? "STANDARD" : request.subscriptionTier().trim().toUpperCase();
        String billingCustomerId = "cus_" + UUID.randomUUID().toString().substring(0, 12);

        String actor = authentication != null ? authentication.getName() : "system";
        userManagementService.createUser(
                request.adminUsername(),
                request.adminPassword(),
                "ADMIN",
                tenantId,
                actor);

        auditLogService.record(
                actor,
                "TENANT_PROVISIONED",
                "TENANT",
                tenantId,
                "{\"tier\":\"" + tier + "\",\"billingCustomerId\":\"" + billingCustomerId + "\"}",
                Instant.now());

        return ResponseEntity.ok(Map.of(
                "tenantId", tenantId,
                "subscriptionTier", tier,
                "billingCustomerId", billingCustomerId,
                "adminUsername", request.adminUsername(),
                "mfaRequired", true,
                "provisionedAt", Instant.now().toString()));
    }

    @GetMapping("/{tenantId}/metering")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE_OFFICER')")
    public ResponseEntity<Map<String, Object>> getTenantMetering(@PathVariable String tenantId) {
        String normalized = tenantId.trim().toUpperCase();
        long userCount = userRepository.findAll().stream()
                .filter(u -> normalized.equalsIgnoreCase(u.getTenantId()))
                .count();
        return ResponseEntity.ok(Map.of(
                "tenantId", normalized,
                "activeUsers", userCount,
                "billingProvider", "stripe-webhook-ready",
                "sampledAt", Instant.now().toString()));
    }

    public record ProvisionTenantRequest(
            String tenantId,
            String subscriptionTier,
            String adminUsername,
            String adminPassword) {}
}
