package com.finops.platform.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserManagementService userService;
    private final TenantAccessService tenantAccessService;

    public UserController(UserManagementService userService, TenantAccessService tenantAccessService) {
        this.userService = userService;
        this.tenantAccessService = tenantAccessService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> createUser(
            @Valid @RequestBody CreateUserRequest req,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userService.assertMfaVerified(actor, mfaCode);
        PlatformUser created = userService.createUser(
                req.username(), req.password(), req.roles(), req.tenantId(), actor);
        return Map.of("username", created.getUsername(), "tenantId", created.getTenantId(), "roles", created.getRoles());
    }

    @PostMapping("/{username}/mfa/enroll")
    @PreAuthorize("hasRole('ADMIN') or #username == authentication.name")
    public Map<String, Object> enrollMfa(
            @PathVariable String username,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        if (!username.equals(actor)) {
            userService.assertMfaVerified(actor, mfaCode);
        }
        Integer currentCodeForTarget = username.equals(actor) ? mfaCode : null;
        String secret = userService.enrollMfa(username, actor, currentCodeForTarget);
        return Map.of("username", username, "mfaSecretBase32", secret);
    }

    @PostMapping("/{username}/mfa/verify")
    @PreAuthorize("hasRole('ADMIN') or #username == authentication.name")
    public Map<String, Object> verifyMfa(
            @PathVariable String username,
            @RequestBody Map<String, Integer> body,
            Principal principal) {
        tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        int code = body.getOrDefault("code", -1);
        return Map.of("username", username, "verified", userService.verifyMfa(username, code));
    }

    @PostMapping("/{username}/mfa/unlock")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> unlockMfa(
            @PathVariable String username,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-MFA-Code", required = false) Integer mfaCode,
            Principal principal) {
        String actor = principal != null ? principal.getName() : null;
        tenantAccessService.requireUser(actor);
        userService.assertMfaVerified(actor, mfaCode);
        userService.unlockMfa(username, username, actor);
        return Map.of("username", username, "status", "MFA_UNLOCKED", "approvedBy", actor);
    }

    public record CreateUserRequest(
            @NotBlank String username,
            @NotBlank String password,
            @NotBlank String roles,
            @NotBlank String tenantId) {
    }
}
