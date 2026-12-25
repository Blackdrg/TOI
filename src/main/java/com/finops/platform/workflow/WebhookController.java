package com.finops.platform.workflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final List<WebhookRegistration> registrations = new CopyOnWriteArrayList<>();

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public WebhookRegistration register(@Valid @RequestBody WebhookRequest request) {
        WebhookRegistration reg = new WebhookRegistration(
                "WH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                request.eventType(),
                request.targetUrl(),
                Instant.now().toString()
        );
        registrations.add(reg);
        return reg;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<WebhookRegistration> list() {
        return List.copyOf(registrations);
    }

    public record WebhookRequest(@NotBlank String eventType, @NotBlank String targetUrl) {}
    public record WebhookRegistration(String webhookId, String eventType, String targetUrl, String createdAt) {}
}
