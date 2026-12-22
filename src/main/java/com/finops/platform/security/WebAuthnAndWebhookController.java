package com.finops.platform.security;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class WebAuthnAndWebhookController {

    private final List<Map<String, Object>> webhooks = new CopyOnWriteArrayList<>();

    @PostMapping("/auth/webauthn/challenge")
    @PreAuthorize("isAuthenticated()")
    public Map<String, Object> webAuthnChallenge(Principal principal) {
        return Map.of(
                "challenge", UUID.randomUUID().toString(),
                "rpId", "finops.local",
                "user", principal != null ? principal.getName() : "unknown",
                "timeoutMs", 60000
        );
    }

    @PostMapping("/webhooks")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> registerWebhook(@RequestBody Map<String, String> body) {
        Map<String, Object> hook = Map.of(
                "webhookId", "WH-" + UUID.randomUUID().toString().substring(0, 8),
                "url", body.getOrDefault("url", ""),
                "event", body.getOrDefault("event", "ORDER_FILLED"),
                "createdAt", Instant.now().toString()
        );
        webhooks.add(hook);
        return hook;
    }

    @GetMapping("/webhooks")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE_OFFICER')")
    public List<Map<String, Object>> listWebhooks() {
        return List.copyOf(webhooks);
    }
}
