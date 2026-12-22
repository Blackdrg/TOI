package com.finops.platform.security;

import com.finops.platform.common.BitemporalTimestamp;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FirstAdminBootstrapService implements ApplicationRunner {

    private final PlatformUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserManagementService userManagementService;
    private final String adminUsername;
    private final String adminPassword;

    public FirstAdminBootstrapService(
            PlatformUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            UserManagementService userManagementService,
            @Value("${FINOPS_BOOTSTRAP_ADMIN_USER:}") String adminUsername,
            @Value("${FINOPS_BOOTSTRAP_ADMIN_PASSWORD:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userManagementService = userManagementService;
        this.adminUsername = adminUsername == null ? "" : adminUsername.trim();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminUsername.isEmpty() && adminPassword.isEmpty()) {
            return;
        }
        bootstrapFirstAdmin(adminUsername, adminPassword);
    }

    @Transactional
    public BootstrapResult bootstrapFirstAdmin(String username, String rawPassword) {
        if (userRepository.count() > 0) {
            throw new IllegalStateException("Refusing first-admin bootstrap: users already exist.");
        }
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.length() < 12) {
            throw new IllegalArgumentException("Bootstrap admin requires non-blank username and password >= 12 chars.");
        }
        Instant now = Instant.now();
        PlatformUser admin = new PlatformUser(
                username.trim(),
                passwordEncoder.encode(rawPassword),
                "ADMIN",
                "ALL",
                true,
                new BitemporalTimestamp(now, now));
        admin.setPasswordChangeRequired(true);
        admin.setMfaSecretShown(false);
        userRepository.save(admin);
        String totpSecret = userManagementService.enrollMfa(admin.getUsername(), admin.getUsername());
        return new BootstrapResult(admin.getUsername(), totpSecret, true, true);
    }

    public record BootstrapResult(String username, String totpSecret, boolean passwordChangeRequired, boolean mfaEnrolled) {
    }
}
