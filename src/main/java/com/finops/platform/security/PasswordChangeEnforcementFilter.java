package com.finops.platform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class PasswordChangeEnforcementFilter extends OncePerRequestFilter {

    private final PlatformUserRepository userRepository;

    public PasswordChangeEnforcementFilter(PlatformUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String rawPath = request.getRequestURI();
        String method = request.getMethod();
        if (isExactExempt(method, rawPath)) {
            chain.doFilter(request, response);
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            PlatformUser user = userRepository.findById(auth.getName()).orElse(null);
            if (user != null && user.isPasswordChangeRequired()) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"PASSWORD_CHANGE_REQUIRED\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean isExactExempt(String method, String rawPath) {
        if ("GET".equals(method) && "/api/v1/auth/me".equals(rawPath)) {
            return true;
        }
        if ("POST".equals(method) && "/api/v1/auth/change-password".equals(rawPath)) {
            return true;
        }
        if ("POST".equals(method) && "/api/v1/auth/mfa/confirm".equals(rawPath)) {
            return true;
        }
        return "GET".equals(method) && "/actuator/health".equals(rawPath);
    }
}
