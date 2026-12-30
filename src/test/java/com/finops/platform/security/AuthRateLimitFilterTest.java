package com.finops.platform.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.FilterChain;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;

class AuthRateLimitFilterTest {

    private static String basicHeader(String user, String pass) {
        return "Basic " + Base64.getEncoder().encodeToString((user + ":" + pass).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void attackerFromDifferentIpCannotLockAdmin() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        String adminBasic = basicHeader("admin", "wrong");
        FilterChain passThrough = (req, res) -> ((MockHttpServletResponse) res).setStatus(200);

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

        MockHttpServletRequest attackerReq = new MockHttpServletRequest();
        attackerReq.setRemoteAddr("203.0.113.50");
        attackerReq.addHeader("Authorization", adminBasic);
        MockHttpServletResponse attackerRes = new MockHttpServletResponse();
        filter.doFilter(attackerReq, attackerRes, passThrough);
        assertEquals(429, attackerRes.getStatus());

        MockHttpServletRequest adminReq = new MockHttpServletRequest();
        adminReq.setRemoteAddr("127.0.0.1");
        adminReq.addHeader("Authorization", adminBasic);
        MockHttpServletResponse adminRes = new MockHttpServletResponse();
        filter.doFilter(adminReq, adminRes, passThrough);
        assertEquals(200, adminRes.getStatus());
    }

    @Test
    void spoofedXForwardedForHeaderIsIgnored() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        String userBasic = basicHeader("trader1", "wrong");
        FilterChain passThrough = (req, res) -> ((MockHttpServletResponse) res).setStatus(200);

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("203.0.113.77");
            req.addHeader("X-Forwarded-For", "10.0.0.1");
            req.addHeader("Authorization", userBasic);
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, (r, s) -> {
                filter.onFailure(new AuthenticationFailureBadCredentialsEvent(
                        new UsernamePasswordAuthenticationToken("trader1", "wrong"),
                        new BadCredentialsException("bad")));
                ((MockHttpServletResponse) s).setStatus(401);
            });
        }

        MockHttpServletRequest realIpReq = new MockHttpServletRequest();
        realIpReq.setRemoteAddr("203.0.113.77");
        realIpReq.addHeader("Authorization", userBasic);
        MockHttpServletResponse realIpRes = new MockHttpServletResponse();
        filter.doFilter(realIpReq, realIpRes, passThrough);
        assertEquals(429, realIpRes.getStatus());

        MockHttpServletRequest spoofedIpReq = new MockHttpServletRequest();
        spoofedIpReq.setRemoteAddr("10.0.0.1");
        spoofedIpReq.addHeader("Authorization", userBasic);
        MockHttpServletResponse spoofedIpRes = new MockHttpServletResponse();
        filter.doFilter(spoofedIpReq, spoofedIpRes, passThrough);
        assertEquals(200, spoofedIpRes.getStatus());
    }

    @Test
    void cacheFloodingDoesNotClearActiveLock() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        String targetBasic = basicHeader("lockedUser", "wrong");
        FilterChain passThrough = (req, res) -> ((MockHttpServletResponse) res).setStatus(200);

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("203.0.113.88");
            req.addHeader("Authorization", targetBasic);
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, (r, s) -> {
                filter.onFailure(new AuthenticationFailureBadCredentialsEvent(
                        new UsernamePasswordAuthenticationToken("lockedUser", "wrong"),
                        new BadCredentialsException("bad")));
                ((MockHttpServletResponse) s).setStatus(401);
            });
        }

        // Flood 10,500 distinct keys to exceed MAX_ENTRIES (10,000)
        for (int i = 0; i < 10_500; i++) {
            MockHttpServletRequest floodReq = new MockHttpServletRequest();
            floodReq.setRemoteAddr("198.51.100." + (i % 250));
            floodReq.addHeader("Authorization", basicHeader("flood" + i, "wrong"));
            MockHttpServletResponse floodRes = new MockHttpServletResponse();
            final String floodUser = "flood" + i;
            filter.doFilter(floodReq, floodRes, (r, s) -> {
                filter.onFailure(new AuthenticationFailureBadCredentialsEvent(
                        new UsernamePasswordAuthenticationToken(floodUser, "wrong"),
                        new BadCredentialsException("bad")));
                ((MockHttpServletResponse) s).setStatus(401);
            });
        }

        MockHttpServletRequest checkReq = new MockHttpServletRequest();
        checkReq.setRemoteAddr("203.0.113.88");
        checkReq.addHeader("Authorization", targetBasic);
        MockHttpServletResponse checkRes = new MockHttpServletResponse();
        filter.doFilter(checkReq, checkRes, passThrough);
        assertEquals(429, checkRes.getStatus());
    }

    @Test
    void concurrentFailuresAreThreadSafe() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter();
        String userBasic = basicHeader("concurrentUser", "wrong");
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    MockHttpServletRequest req = new MockHttpServletRequest();
                    req.setRemoteAddr("203.0.113.99");
                    req.addHeader("Authorization", userBasic);
                    MockHttpServletResponse res = new MockHttpServletResponse();
                    filter.doFilter(req, res, (r, s) -> {
                        filter.onFailure(new AuthenticationFailureBadCredentialsEvent(
                                new UsernamePasswordAuthenticationToken("concurrentUser", "wrong"),
                                new BadCredentialsException("bad")));
                        ((MockHttpServletResponse) s).setStatus(401);
                    });
                } catch (Exception ignored) {
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
        pool.shutdown();

        MockHttpServletRequest checkReq = new MockHttpServletRequest();
        checkReq.setRemoteAddr("203.0.113.99");
        checkReq.addHeader("Authorization", userBasic);
        MockHttpServletResponse checkRes = new MockHttpServletResponse();
        filter.doFilter(checkReq, checkRes, (req, res) -> ((MockHttpServletResponse) res).setStatus(200));
        assertEquals(429, checkRes.getStatus());
    }
}
