package com.finops.platform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces brute-force lockout on repeated failed HTTP Basic authentication attempts.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_FAILURES = 5;
    private static final long LOCKOUT_SECONDS = 300;

    private final ConcurrentHashMap<String, AtomicInteger> failureCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lockedUntil = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String username = extractBasicUsername(request);
        if (username != null) {
            Instant until = lockedUntil.get(username);
            if (until != null && Instant.now().isBefore(until)) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Account temporarily locked\"}");
                return;
            }
            if (until != null) {
                lockedUntil.remove(username);
                failureCounts.remove(username);
            }
        }
        filterChain.doFilter(request, response);
    }

    @EventListener
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        if (event.getAuthentication() == null || event.getAuthentication().getName() == null) {
            return;
        }
        String username = event.getAuthentication().getName();
        int count = failureCounts.computeIfAbsent(username, k -> new AtomicInteger(0)).incrementAndGet();
        if (count >= MAX_FAILURES) {
            lockedUntil.put(username, Instant.now().plusSeconds(LOCKOUT_SECONDS));
        }
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() != null && event.getAuthentication().getName() != null) {
            String username = event.getAuthentication().getName();
            failureCounts.remove(username);
            lockedUntil.remove(username);
        }
    }

    private static String extractBasicUsername(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Basic ")) {
            return null;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(auth.substring(6).trim()), StandardCharsets.UTF_8);
            int idx = decoded.indexOf(':');
            return idx > 0 ? decoded.substring(0, idx) : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
