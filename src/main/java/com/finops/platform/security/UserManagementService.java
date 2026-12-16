package com.finops.platform.security;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import java.time.Instant;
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

    public UserManagementService(
            PlatformUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TotpMfaService mfaService,
            AesGcmEncryptionService encryptionService,
            AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mfaService = mfaService;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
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
        PlatformUser user = userRepository.findById(username)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));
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
}
