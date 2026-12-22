package com.finops.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FirstAdminBootstrapTest {

    @Autowired
    private FirstAdminBootstrapService bootstrapService;

    @Autowired
    private PlatformUserRepository userRepository;

    @Test
    void createsFirstAdminWhenEmptyAndRefusesWhenAnyUserExists() {
        userRepository.deleteAll();
        assertThat(userRepository.count()).isZero();

        var result = bootstrapService.bootstrapFirstAdmin("root_admin", "StrongPass!2026#");
        assertThat(result.username()).isEqualTo("root_admin");
        assertThat(result.mfaEnrolled()).isTrue();
        assertThat(result.passwordChangeRequired()).isTrue();
        assertThat(result.totpSecret()).isNotBlank();
        assertThat(userRepository.count()).isEqualTo(1);

        assertThatThrownBy(() -> bootstrapService.bootstrapFirstAdmin("second_admin", "AnotherStrong!2026"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("users already exist");
    }

    @Test
    void rejectsWeakPasswordAndBlankUsername() {
        userRepository.deleteAll();
        assertThatThrownBy(() -> bootstrapService.bootstrapFirstAdmin("root_admin", "weak"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("password >= 12");
        assertThatThrownBy(() -> bootstrapService.bootstrapFirstAdmin("  ", "StrongPass!2026#"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
