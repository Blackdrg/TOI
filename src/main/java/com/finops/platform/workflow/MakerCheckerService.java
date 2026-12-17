package com.finops.platform.workflow;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.referencedata.AccountRepository;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.TenantAccessService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enforces four-eyes maker-checker approval on sensitive operations.
 */
@Service
public class MakerCheckerService {

    private final ApprovalRequestRepository repository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantAccessService tenantAccessService;
    private final AccountRepository accountRepository;

    public MakerCheckerService(
            ApprovalRequestRepository repository,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher,
            TenantAccessService tenantAccessService,
            AccountRepository accountRepository) {
        this.repository = repository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
        this.tenantAccessService = tenantAccessService;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public ApprovalRequest submit(String requestType, String entityId, String payload, String maker) {
        DecimalRules.requirePresent(requestType, "requestType");
        DecimalRules.requirePresent(entityId, "entityId");
        DecimalRules.requirePresent(payload, "payload");
        DecimalRules.requirePresent(maker, "maker");

        PlatformUser user = tenantAccessService.requireUser(maker);
        String tenantId = user.getTenantId();
        var acctOpt = accountRepository.findById(entityId);
        if (acctOpt.isPresent()) {
            tenantAccessService.assertCanAccessTenant(maker, acctOpt.get().getTenantId());
            tenantId = acctOpt.get().getTenantId();
        }

        Instant now = Instant.now();
        String requestId = UUID.randomUUID().toString();
        ApprovalRequest request = new ApprovalRequest(
                requestId, requestType, entityId, payload, maker, new BitemporalTimestamp(now, now));
        request.setTenantId(tenantId);
        ApprovalRequest saved = repository.save(request);

        auditLogService.record(maker, "APPROVAL_SUBMITTED", "APPROVAL_REQUEST", requestId, payload, now);
        return saved;
    }

    @Transactional
    public ApprovalRequest decide(String requestId, boolean approve, String checker, String reason) {
        DecimalRules.requirePresent(requestId, "requestId");
        DecimalRules.requirePresent(checker, "checker");

        ApprovalRequest request = repository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown approval request: " + requestId));
        tenantAccessService.assertCanAccessTenant(checker, request.getTenantId());

        if (request.getStatus() != ApprovalStatus.PENDING) {
            throw new IllegalStateException("Approval request already decided: " + request.getStatus());
        }
        if (request.getMaker().equalsIgnoreCase(checker)) {
            throw new IllegalArgumentException("Maker and checker must be different users (four-eyes violation)");
        }

        Instant now = Instant.now();
        if (approve) {
            request.approve(checker, reason, now);
            auditLogService.record(checker, "APPROVAL_APPROVED", "APPROVAL_REQUEST", requestId, reason, now);
            eventPublisher.publishEvent(new ApprovalGrantedEvent(
                    requestId, request.getRequestType(), request.getEntityId(),
                    request.getPayload(), request.getMaker(), checker));
        } else {
            request.reject(checker, reason, now);
            auditLogService.record(checker, "APPROVAL_REJECTED", "APPROVAL_REQUEST", requestId, reason, now);
        }
        return repository.save(request);
    }
}
