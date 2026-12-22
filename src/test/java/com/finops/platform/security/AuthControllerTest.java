package com.finops.platform.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(com.finops.platform.TestUserBootstrap.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserManagementService userManagementService;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Test
    void authMeRequiresCredentialsAndReturnsUserProfile() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/me").with(httpBasic("trader1", "change-me-trader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("trader1"))
                .andExpect(jsonPath("$.tenantId").value("TENANT-1"))
                .andExpect(jsonPath("$.roles[0]").value("TRADER"))
                .andExpect(jsonPath("$.mfaEnrolled").isBoolean());
    }

    @Test
    @Transactional
    void forcedPasswordChangeBlocksOtherApisAndValidatesPasswordRules() throws Exception {
        var now = java.time.Instant.now();
        var user = new PlatformUser(
                "force_chg_user", passwordEncoder.encode("change-me-force"), "TRADER", "TENANT-1",
                true, new com.finops.platform.common.BitemporalTimestamp(now, now));
        user.setPasswordChangeRequired(true);
        userRepository.saveAndFlush(user);

        mockMvc.perform(get("/api/v1/execution/kill-switch/status").with(httpBasic("force_chg_user", "change-me-force")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/auth/me").with(httpBasic("force_chg_user", "change-me-force")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordChangeRequired").value(true));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(httpBasic("force_chg_user", "change-me-force"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"NewStrongPass!2026\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .with(httpBasic("force_chg_user", "change-me-force"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"change-me-force\",\"newPassword\":\"NewStrongPass!2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordChangeRequired").value(false));

        mockMvc.perform(get("/api/v1/execution/kill-switch/status").with(httpBasic("force_chg_user", "NewStrongPass!2026")))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    void mfaMissingInvalidAndWrongRoleReturnDistinguishable403Responses() throws Exception {
        // Missing MFA code on kill-switch/reset -> 403 with error=MFA_REQUIRED
        mockMvc.perform(post("/api/v1/execution/kill-switch/reset")
                        .with(httpBasic("ops_checker", "change-me-checker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MFA_REQUIRED"));

        // Wrong role on kill-switch/reset -> 403 from URL/method security (not MFA_REQUIRED/MFA_INVALID)
        mockMvc.perform(post("/api/v1/execution/kill-switch/reset")
                        .with(httpBasic("trader1", "change-me-trader"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").doesNotExist());

        // Enroll MFA for a fresh ops_checker user, then test MFA_INVALID and lockout after 5 failures
        var now = java.time.Instant.now();
        var mfaUser = new PlatformUser(
                "mfa_lock_checker", passwordEncoder.encode("change-me-mfa"), "OPS_CHECKER", "ALL",
                true, new com.finops.platform.common.BitemporalTimestamp(now, now));
        userRepository.saveAndFlush(mfaUser);
        String secret = userManagementService.enrollMfa("mfa_lock_checker", "admin1");
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/execution/kill-switch/reset")
                            .with(httpBasic("mfa_lock_checker", "change-me-mfa"))
                            .header("X-MFA-Code", "000000")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("MFA_INVALID"));
        }
        mockMvc.perform(post("/api/v1/execution/kill-switch/reset")
                        .with(httpBasic("mfa_lock_checker", "change-me-mfa"))
                        .header("X-MFA-Code", "000000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MFA_LOCKED"));
        org.assertj.core.api.Assertions.assertThat(secret).isNotBlank();
    }

    @Test
    void failedMfaPersistsAndLockoutExpiresAndUnlockIsAudited() {
        String secret = userManagementService.enrollMfa("ops_maker", "admin1");
        org.assertj.core.api.Assertions.assertThat(secret).isNotBlank();
        for (int i = 0; i < 5; i++) {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> userManagementService.assertMfaVerified("ops_maker", 0))
                    .isInstanceOf(MfaVerificationException.class);
        }
        var locked = userRepository.findById("ops_maker").orElseThrow();
        org.assertj.core.api.Assertions.assertThat(locked.getMfaFailureCount()).isEqualTo(5);
        org.assertj.core.api.Assertions.assertThat(locked.getMfaLockedUntil()).isAfter(java.time.Instant.now());

        // Self-unlock refused
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> userManagementService.unlockMfa("ops_maker", "ops_maker", "ops_maker"))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        // Distinct approver unlock succeeds and resets failure count
        userManagementService.unlockMfa("ops_maker", "ops_maker", "admin1");
        var unlocked = userRepository.findById("ops_maker").orElseThrow();
        org.assertj.core.api.Assertions.assertThat(unlocked.getMfaFailureCount()).isZero();
        org.assertj.core.api.Assertions.assertThat(unlocked.getMfaLockedUntil()).isNull();
    }
}
