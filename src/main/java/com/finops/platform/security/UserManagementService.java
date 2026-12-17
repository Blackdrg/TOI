package com.finops.platform.security;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.workflow.ApprovalRequest;
import com.finops.platform.workflow.ApprovalRequestRepository;
import com.finops.platform.workflow.ApprovalStatus;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserManagementService {

    private final PlatformUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpMfaService mfaService;
    private final AesGcmEncryptionService encryptionService;
    private final AuditLogService auditLogService;
    private final ApprovalRequestRepository approvalRequestRepository;

    public UserManagementService(
            PlatformUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TotpMfaService mfaService,
            AesGcmEncryptionService encryptionService,
            AuditLogService auditLogService,
            ApprovalRequestRepository approvalRequestRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mfaService = mfaService;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
        this.approvalRequestRepository = approvalRequestRepository;
    }

    @Transactional
    public PlatformUser createUser(String username, String rawPassword, String roles, String tenantId, String actor) {
        if (userRepository.existsById(username)) {
            throw new IllegalArgumentException("User already exists: " + username);
        }
        Instant now = Instant.now();
        PlatformUser user = new PlatformUser(
                username,
                passwordEncoder.encode(rawPassword),
                roles,
                tenantId,
                true,
                new BitemporalTimestamp(now, now));
        PlatformUser saved = userRepository.save(user);
        auditLogService.record(actor, "USER_CREATED", "PLATFORM_USER", username, "tenant=" + tenantId + "|roles=" + roles, now);
        return saved;
    }

    @Transactional
    public String enrollMfa(String username, String actor) {
        return enrollMfa(username, actor, null);
    }

    @Transactional
    public String enrollMfa(String username, String actor, Integer currentMfaCode) {
        PlatformUser user = userRepository.findById(username)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));
        if (user.isMfaEnabled()) {
            boolean validCurrentCode = currentMfaCode != null && verifyMfa(username, currentMfaCode);
            if (!validCurrentCode) {
                Optional<ApprovalRequest> approvedReset = approvalRequestRepository
                        .findByStatusOrderByTimestampRecordedTimeAsc(ApprovalStatus.APPROVED)
                        .stream()
                        .filter(r -> "MFA_RESET".equals(r.getRequestType()) && username.equals(r.getEntityId()))
                        .findFirst();
                if (approvedReset.isEmpty()) {
                    throw new AccessDeniedException(
                            "MFA re-enrollment blocked: current X-MFA-Code or approved MFA_RESET required for " + username);
                }
                approvedReset.get().markConsumed();
                approvalRequestRepository.save(approvedReset.get());
            }
        }
        String secret = mfaService.generateSecretBase32();
        String encrypted = encryptionService.encrypt(secret);
        user.configureMfa(encrypted);
        userRepository.save(user);
        auditLogService.record(actor, "MFA_ENROLLED", "PLATFORM_USER", username, "totp_enabled", Instant.now());
        return secret;
    }

    @Transactional(readOnly = true)
    public boolean verifyMfa(String username, int totpCode) {
        PlatformUser user = userRepository.findById(username)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));
        if (!user.isMfaEnabled() || user.getMfaSecretEncrypted() == null) {
            return false;
        }
        String secret = encryptionService.decrypt(user.getMfaSecretEncrypted());
        return mfaService.verifyCode(secret, totpCode, Instant.now());
    }

    @Transactional(readOnly = true)
    public boolean isPrivilegedRole(PlatformUser user) {
        if (user == null || user.getRoles() == null) {
            return false;
        }
        for (String role : user.getRoles().split(",")) {
            String r = role.trim().toUpperCase();
            if ("ADMIN".equals(r) || "OPS_CHECKER".equals(r) || "COMPLIANCE_OFFICER".equals(r)) {
                return true;
            }
        }
        return false;
    }

    @Transactional(readOnly = true)
    public void assertMfaVerified(String username, Integer totpCode) {
        if (username == null || username.isBlank()) {
            throw new AccessDeniedException("Missing authenticated user for MFA check");
        }
        PlatformUser user = userRepository.findById(username)
                .orElseThrow(() -> new AccessDeniedException("Unknown user for MFA check: " + username));
        if (!user.isMfaEnabled() || user.getMfaSecretEncrypted() == null) {
            throw new AccessDeniedException("MFA enrollment required for sensitive action for user " + username);
        }
        if (totpCode == null || !verifyMfa(username, totpCode)) {
            throw new AccessDeniedException("Valid X-MFA-Code required for user " + username);
        }
    }

    @Transactional(readOnly = true)
    public void assertMfaVerifiedIfEnabled(String username, Integer totpCode) {
        assertMfaVerified(username, totpCode);
    }
}
