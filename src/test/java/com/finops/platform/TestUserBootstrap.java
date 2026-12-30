package com.finops.platform;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Test-only user seeder for MockMvc integration tests (main source has zero hardcoded passwords).
 */
@TestComponent
@Profile("test")
public class TestUserBootstrap {

    private final PlatformUserRepository userRepository;
    private final PasswordEncoder encoder;

    public TestUserBootstrap(PlatformUserRepository userRepository, PasswordEncoder encoder) {
        this.userRepository = userRepository;
        this.encoder = encoder;
    }

    @PostConstruct
    void seedUsers() {
        Instant now = Instant.now();
        BitemporalTimestamp ts = new BitemporalTimestamp(now, now);
        seed("trader1", "change-me-trader", "TRADER", "TENANT-1", ts);
        seed("feed_service", "change-me-feed", "FEED_SERVICE", "TENANT-1", ts);
        seed("ops_maker", "change-me-maker", "OPS_MAKER", "TENANT-1", ts);
        seed("ops_checker", "change-me-checker", "OPS_CHECKER", "TENANT-1", ts);
        seed("compliance1", "change-me-compliance", "COMPLIANCE_OFFICER", "ALL", ts);
        seed("admin1", "change-me-admin", "ADMIN", "ALL", ts);
    }

    private void seed(String username, String rawPass, String roles, String tenantId, BitemporalTimestamp ts) {
        if (!userRepository.existsById(username)) {
            userRepository.save(new PlatformUser(username, encoder.encode(rawPass), roles, tenantId, true, ts));
        }
    }
}
