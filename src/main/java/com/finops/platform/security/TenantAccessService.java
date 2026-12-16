package com.finops.platform.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Enforces firm/tenant isolation so users from one firm cannot access another firm's accounts.
 */
@Service
public class TenantAccessService {

    private final PlatformUserRepository userRepository;

    public TenantAccessService(PlatformUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void assertCanAccessTenant(String username, String accountTenantId) {
        if (username == null || username.isBlank()) {
            throw new AccessDeniedException("Missing authenticated user");
        }
        PlatformUser user = userRepository.findById(username)
                .orElseThrow(() -> new AccessDeniedException("Unknown user: " + username));
        if ("ALL".equalsIgnoreCase(user.getTenantId())) {
            return;
        }
        if (!user.getTenantId().equals(accountTenantId)) {
            throw new AccessDeniedException("Cross-tenant access denied for user " + username);
        }
    }

    public void assertCanAccessTenantIfUserExists(String username, String accountTenantId) {
        if (username == null) {
            return;
        }
        userRepository.findById(username).ifPresent(user -> {
            if (!"ALL".equalsIgnoreCase(user.getTenantId()) && !user.getTenantId().equals(accountTenantId)) {
                throw new AccessDeniedException("Cross-tenant access denied for user " + username);
            }
        });
    }
}
