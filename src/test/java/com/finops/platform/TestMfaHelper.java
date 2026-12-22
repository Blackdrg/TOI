package com.finops.platform;

import com.finops.platform.security.AesGcmEncryptionService;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.finops.platform.security.TotpMfaService;
import com.finops.platform.security.UserManagementService;
import java.time.Instant;
import org.springframework.boot.test.context.TestComponent;

@TestComponent
public class TestMfaHelper {

    private final PlatformUserRepository userRepository;
    private final UserManagementService userManagementService;
    private final AesGcmEncryptionService encryptionService;
    private final TotpMfaService mfaService;

    public TestMfaHelper(
            PlatformUserRepository userRepository,
            UserManagementService userManagementService,
            AesGcmEncryptionService encryptionService,
            TotpMfaService mfaService) {
        this.userRepository = userRepository;
        this.userManagementService = userManagementService;
        this.encryptionService = encryptionService;
        this.mfaService = mfaService;
    }

    public int ensureEnrolledAndGetCode(String username) {
        PlatformUser user = userRepository.findById(username).orElseThrow();
        String secret = user.isMfaEnabled() && user.getMfaSecretEncrypted() != null
                ? encryptionService.decrypt(user.getMfaSecretEncrypted())
                : userManagementService.enrollMfa(username, "admin1");
        user = userRepository.findById(username).orElseThrow();
        user.setLastTotpStep(null);
        user.setMfaFailureCount(0);
        user.setMfaLockedUntil(null);
        userRepository.saveAndFlush(user);
        return mfaService.generateCodeForStep(secret, Instant.now().getEpochSecond() / 30);
    }
}
