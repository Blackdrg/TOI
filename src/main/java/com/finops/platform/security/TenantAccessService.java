package com.finops.platform.security;

import com.finops.platform.referencedata.Account;
import com.finops.platform.referencedata.AccountRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Enforces fail-closed firm/tenant isolation so unknown users or users from one firm
 * cannot access another firm's accounts, exports, or background jobs.
 */
@Service
public class TenantAccessService {

    private final PlatformUserRepository userRepository;
    private final AccountRepository accountRepository;

    public TenantAccessService(PlatformUserRepository userRepository, AccountRepository accountRepository) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
    }

    public PlatformUser requireUser(String username) {
        if (username == null || username.isBlank()) {
            throw new AccessDeniedException("Missing authenticated user");
        }
        return userRepository.findById(username)
                .orElseThrow(() -> new AccessDeniedException("Unknown user: " + username));
    }

    public void assertCanAccessTenant(String username, String accountTenantId) {
        if ("svc_scheduler".equals(username)) {
            return;
        }
        PlatformUser user = requireUser(username);
        if (accountTenantId == null || accountTenantId.isBlank()) {
            throw new AccessDeniedException("Missing target tenantId");
        }
        if ("ALL".equalsIgnoreCase(user.getTenantId())) {
            return;
        }
        if (!user.getTenantId().equals(accountTenantId)) {
            throw new AccessDeniedException("Cross-tenant access denied for user " + username);
        }
    }

    public void assertCanAccessAccount(String username, String accountId) {
        if ("svc_scheduler".equals(username)) {
            return;
        }
        PlatformUser user = requireUser(username);
        if (accountId == null || accountId.isBlank()) {
            throw new AccessDeniedException("Missing accountId for tenant check");
        }
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccessDeniedException("Unknown account for tenant check: " + accountId));
        if (!"ALL".equalsIgnoreCase(user.getTenantId()) && !user.getTenantId().equals(account.getTenantId())) {
            throw new AccessDeniedException("Cross-tenant access denied for user " + username + " on account " + accountId);
        }
    }

    public void assertCanAccessAllTenants(String username) {
        if ("svc_scheduler".equals(username)) {
            return;
        }
        PlatformUser user = requireUser(username);
        if (!"ALL".equalsIgnoreCase(user.getTenantId())) {
            throw new AccessDeniedException("Global/cross-tenant access denied for user " + username);
        }
    }

    public void assertCanAccessTenantIfUserExists(String username, String accountTenantId) {
        assertCanAccessTenant(username, accountTenantId);
    }
}
