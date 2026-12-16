package com.finops.platform.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditLogService auditLogService;
    private final AuditEventRepository auditEventRepository;

    public AuditController(AuditLogService auditLogService, AuditEventRepository auditEventRepository) {
        this.auditLogService = auditLogService;
        this.auditEventRepository = auditEventRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'OPS_CHECKER', 'ADMIN')")
    public Page<AuditEvent> listAuditEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        int safeSize = Math.min(Math.max(1, size), 500);
        return auditEventRepository.findAll(PageRequest.of(Math.max(0, page), safeSize, Sort.by("seqNo").ascending()));
    }

    @GetMapping("/verify")
    @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER', 'OPS_CHECKER', 'ADMIN')")
    public AuditLogService.ChainVerificationResult verifyChain() {
        return auditLogService.verifyChain();
    }
}
