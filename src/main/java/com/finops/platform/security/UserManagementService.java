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
    private static final int MAX_MFA_FAILURES = 5;
    private static final long MFA_LOCKOUT_SECONDS = 900L;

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

    @Transactional(noRollbackFor = MfaVerificationException.class)
    public void assertMfaVerified(String username, Integer totpCode) {
        if (username == null || username.isBlank()) {
            throw new AccessDeniedException("Missing authenticated user for MFA check");
        }
        PlatformUser user = userRepository.findByUsernameForUpdate(username)
                .orElseThrow(() -> new AccessDeniedException("Unknown user for MFA check: " + username));
        if (!user.isMfaEnabled() || user.getMfaSecretEncrypted() == null) {
            throw new MfaVerificationException("MFA_REQUIRED", "MFA enrollment required");
        }
        Instant now = Instant.now();
        if (user.getMfaLockedUntil() != null && user.getMfaLockedUntil().isAfter(now)) {
            throw new MfaVerificationException("MFA_LOCKED", "MFA temporarily locked after repeated invalid attempts");
        }
        if (totpCode == null) {
            throw new MfaVerificationException("MFA_REQUIRED", "Valid X-MFA-Code required");
        }
        if (!verifyMfa(username, totpCode)) {
            int failures = user.getMfaFailureCount() + 1;
            user.setMfaFailureCount(failures);
            if (failures >= MAX_MFA_FAILURES && failures % MAX_MFA_FAILURES == 0) {
                long lockSeconds = failures >= 15 ? 86400L : (failures >= 10 ? 3600L : MFA_LOCKOUT_SECONDS);
                user.setMfaLockedUntil(now.plusSeconds(lockSeconds));
                auditLogService.record(username, "MFA_LOCKED", "USER", username, "Locked for " + lockSeconds + "s after " + failures + " invalid attempts", now);
            }
            userRepository.save(user);
            throw new MfaVerificationException("MFA_INVALID", "Invalid X-MFA-Code");
        }
        long step = now.getEpochSecond() / 30L;
        if (user.getLastTotpStep() != null && user.getLastTotpStep() == step) {
            throw new MfaVerificationException("MFA_INVALID", "Invalid X-MFA-Code");
        }
        user.setLastTotpStep(step);
        user.setMfaFailureCount(0);
        user.setMfaLockedUntil(null);
        userRepository.save(user);
    }

    @Transactional
    public void unlockMfa(String targetUsername, String requester, String approver) {
        if (requester == null || approver == null || requester.isBlank() || approver.isBlank() || requester.equals(approver)) {
            throw new AccessDeniedException("MFA unlock requires a distinct second approver.");
        }
        PlatformUser user = userRepository.findByUsernameForUpdate(targetUsername)
                .orElseThrow(() -> new AccessDeniedException("Unknown user: " + targetUsername));
        user.setMfaFailureCount(0);
        user.setMfaLockedUntil(null);
        userRepository.save(user);
        auditLogService.record(requester, "MFA_UNLOCKED", "USER", targetUsername,
                "Unlocked by " + requester + " approved by " + approver, Instant.now());
    }

    @Transactional(readOnly = true)
    public void assertMfaVerifiedIfEnabled(String username, Integer totpCode) {
        assertMfaVerified(username, totpCode);
    }
}
