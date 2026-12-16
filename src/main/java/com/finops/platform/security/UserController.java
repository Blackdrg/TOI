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

    public UserController(UserManagementService userService) {
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> createUser(@Valid @RequestBody CreateUserRequest req, Principal principal) {
        PlatformUser created = userService.createUser(
                req.username(), req.password(), req.roles(), req.tenantId(), principal.getName());
        return Map.of("username", created.getUsername(), "tenantId", created.getTenantId(), "roles", created.getRoles());
    }

    @PostMapping("/{username}/mfa/enroll")
    @PreAuthorize("hasRole('ADMIN') or #username == authentication.name")
    public Map<String, Object> enrollMfa(@PathVariable String username, Principal principal) {
        String secret = userService.enrollMfa(username, principal.getName());
        return Map.of("username", username, "mfaSecretBase32", secret);
    }

    @PostMapping("/{username}/mfa/verify")
    @PreAuthorize("hasRole('ADMIN') or #username == authentication.name")
    public Map<String, Object> verifyMfa(@PathVariable String username, @RequestBody Map<String, Integer> body) {
        int code = body.getOrDefault("code", -1);
        return Map.of("username", username, "verified", userService.verifyMfa(username, code));
    }

    public record CreateUserRequest(
            @NotBlank String username,
            @NotBlank String password,
            @NotBlank String roles,
            @NotBlank String tenantId) {
    }
}
