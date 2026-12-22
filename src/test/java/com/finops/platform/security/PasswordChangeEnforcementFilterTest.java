package com.finops.platform.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.TestUserBootstrap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
@Transactional
class PasswordChangeEnforcementFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformUserRepository userRepository;

    @Test
    void blocksBypassAttemptsAndWebSocketWhileAllowingExactExemptPaths() throws Exception {
        var user = userRepository.findById("trader1").orElseThrow();
        user.setPasswordChangeRequired(true);
        userRepository.saveAndFlush(user);

        String[] blockedPaths = {
            "/api/v1/trades",
            "/api/v1/auth/me/../trades",
            "/api/v1/auth/me/%2e%2e/trades",
            "/api/v1/auth/me/",
            "/api/v1/auth//me",
            "/API/V1/AUTH/ME",
            "/api/v1/auth/me;jsessionid=123",
            "/ws/stream"
        };

        for (String path : blockedPaths) {
            try {
                mockMvc.perform(get(java.net.URI.create(path)).with(httpBasic("trader1", "change-me-trader")))
                        .andExpect(result -> {
                            int s = result.getResponse().getStatus();
                            if (s != 400 && s != 403 && s != 404) {
                                throw new AssertionError("Expected 400/403/404 for " + path + " but got " + s);
                            }
                        });
            } catch (org.springframework.security.web.firewall.RequestRejectedException ignored) {
                // Blocked by Spring Security StrictHttpFirewall before reaching controllers
            }
        }

        mockMvc.perform(get("/api/v1/auth/me").with(httpBasic("trader1", "change-me-trader")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
