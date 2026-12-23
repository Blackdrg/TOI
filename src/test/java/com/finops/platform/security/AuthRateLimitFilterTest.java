package com.finops.platform.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.FilterChain;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;

class AuthRateLimitFilterTest {

    @Test
    void attackerFromDifferentIpCannotLockAdmin() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        String adminBasic = "Basic " + Base64.getEncoder().encodeToString("admin:wrong".getBytes(StandardCharsets.UTF_8));
        FilterChain passThroughChain = (req, res) -> ((MockHttpServletResponse) res).setStatus(200);

        // Attacker from 203.0.113.50 fails 5 times for admin
        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("203.0.113.50");
            req.addHeader("Authorization", adminBasic);
            MockHttpServletResponse res = new MockHttpServletResponse();

            filter.doFilter(req, res, (r, s) -> {
                filter.onFailure(new AuthenticationFailureBadCredentialsEvent(
                        new UsernamePasswordAuthenticationToken("admin", "wrong"),
                        new BadCredentialsException("bad")));
                ((MockHttpServletResponse) s).setStatus(401);
            });
        }

        // Attacker IP is now rate-limited (429)
        MockHttpServletRequest attackerReq = new MockHttpServletRequest();
        attackerReq.setRemoteAddr("203.0.113.50");
        attackerReq.addHeader("Authorization", adminBasic);
        MockHttpServletResponse attackerRes = new MockHttpServletResponse();
        filter.doFilter(attackerReq, attackerRes, passThroughChain);
        assertEquals(429, attackerRes.getStatus());

        // Legitimate admin from 127.0.0.1 is NOT locked out
        MockHttpServletRequest adminReq = new MockHttpServletRequest();
        adminReq.setRemoteAddr("127.0.0.1");
        adminReq.addHeader("Authorization", adminBasic);
        MockHttpServletResponse adminRes = new MockHttpServletResponse();
        filter.doFilter(adminReq, adminRes, passThroughChain);
        assertEquals(200, adminRes.getStatus());
    }
}
