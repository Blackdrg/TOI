package com.finops.platform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces brute-force lockout on repeated failed HTTP Basic authentication attempts,
 * keyed by username and client IP in a bounded LRU cache so unauthenticated attempts
 * from one IP cannot lock out a username for other clients.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_FAILURES = 5;
    private static final long LOCKOUT_SECONDS = 300;
    private static final int MAX_ENTRIES = 10_000;

    private static final class AttemptState {
        int failures;
        Instant lockedUntil;
    }

    private final Map<String, AttemptState> attempts = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, AttemptState> eldest) {
                    return size() > MAX_ENTRIES;
                }
            });

    private final ThreadLocal<String> currentClientIp = new ThreadLocal<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String clientIp = resolveClientIp(request);
        String username = extractBasicUsername(request);
        if (username != null) {
            String key = cacheKey(username, clientIp);
            AttemptState state = attempts.get(key);
            if (state != null && state.lockedUntil != null) {
                if (Instant.now().isBefore(state.lockedUntil)) {
                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Account temporarily locked\"}");
                    return;
                }
                attempts.remove(key);
            }
        }
        currentClientIp.set(clientIp);
        try {
            filterChain.doFilter(request, response);
        } finally {
            currentClientIp.remove();
        }
    }

    @EventListener
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        if (event.getAuthentication() == null || event.getAuthentication().getName() == null) {
            return;
        }
        String username = event.getAuthentication().getName();
        String clientIp = currentClientIp.get();
        if (clientIp == null) {
            clientIp = "unknown";
        }
        String key = cacheKey(username, clientIp);
        synchronized (attempts) {
            AttemptState state = attempts.computeIfAbsent(key, k -> new AttemptState());
            state.failures++;
            if (state.failures >= MAX_FAILURES) {
                state.lockedUntil = Instant.now().plusSeconds(LOCKOUT_SECONDS);
            }
        }
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() != null && event.getAuthentication().getName() != null) {
            String username = event.getAuthentication().getName();
            String clientIp = currentClientIp.get();
            if (clientIp == null) {
                clientIp = "unknown";
            }
            attempts.remove(cacheKey(username, clientIp));
        }
    }

    private static String cacheKey(String username, String clientIp) {
        return username + "|" + clientIp;
    }

    private static String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr : "unknown";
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
