package com.finops.platform.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final TenantAccessService tenantAccessService;
    private final PlatformUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AesGcmEncryptionService encryptionService;
    private final UserManagementService userManagementService;
    private final ShortLivedTokenService tokenService;

    public AuthController(
            TenantAccessService tenantAccessService,
            PlatformUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AesGcmEncryptionService encryptionService,
            UserManagementService userManagementService,
            ShortLivedTokenService tokenService) {
        this.tenantAccessService = tenantAccessService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.encryptionService = encryptionService;
        this.userManagementService = userManagementService;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest req) {
        PlatformUser user = tenantAccessService.requireUser(req.username());
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new AccessDeniedException("Invalid username or password.");
        }
        String token = tokenService.issueToken(user.getUsername());
        List<String> roles = Arrays.stream(user.getRoles().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return Map.of(
                "token", token,
                "expiresInSeconds", tokenService.getTtlSeconds(),
                "username", user.getUsername(),
                "roles", roles,
                "tenantId", user.getTenantId(),
                "mfaEnrolled", user.isMfaEnabled(),
                "passwordChangeRequired", user.isPasswordChangeRequired(),
                "mfaSecretConfirmed", user.isMfaSecretShown()
        );
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    @GetMapping("/me")
    public Map<String, Object> me(Principal principal) {
        PlatformUser user = tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        List<String> roles = Arrays.stream(user.getRoles().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return Map.of(
                "username", user.getUsername(),
                "roles", roles,
                "tenantId", user.getTenantId(),
                "mfaEnrolled", user.isMfaEnabled(),
                "passwordChangeRequired", user.isPasswordChangeRequired(),
                "mfaSecretConfirmed", user.isMfaSecretShown()
        );
    }

    @PostMapping("/change-password")
    @Transactional
    public Map<String, Object> changePassword(@Valid @RequestBody ChangePasswordRequest req, Principal principal) {
        PlatformUser user = tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new AccessDeniedException("Current password is incorrect.");
        }
        if (req.newPassword().equals(req.currentPassword())) {
            throw new IllegalArgumentException("New password must differ from current password.");
        }
        if (req.newPassword().length() < 12) {
            throw new IllegalArgumentException("Password must be at least 12 characters.");
        }
        user.updatePasswordHash(passwordEncoder.encode(req.newPassword()));
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "PASSWORD_CHANGED");
        resp.put("passwordChangeRequired", false);
        if (!user.isMfaSecretShown() && user.getMfaSecretEncrypted() != null) {
            resp.put("mfaSecret", encryptionService.decrypt(user.getMfaSecretEncrypted()));
        }
        userRepository.save(user);
        return resp;
    }

    @PostMapping("/mfa/confirm")
    @Transactional
    public Map<String, Object> confirmMfa(@Valid @RequestBody ConfirmMfaRequest req, Principal principal) {
        PlatformUser user = tenantAccessService.requireUser(principal != null ? principal.getName() : null);
        userManagementService.assertMfaVerified(user.getUsername(), req.code());
        user.setMfaSecretShown(true);
        userRepository.save(user);
        return Map.of("status", "MFA_CONFIRMED", "mfaSecretConfirmed", true);
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {
    }

    public record ConfirmMfaRequest(int code) {
    }
}
