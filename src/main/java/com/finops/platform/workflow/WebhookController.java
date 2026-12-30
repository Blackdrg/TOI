package com.finops.platform.workflow;

import com.finops.platform.security.TenantAccessService;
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

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final WebhookRegistrationRepository registrationRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final TenantAccessService tenantAccessService;

    public WebhookController(
            WebhookRegistrationRepository registrationRepository,
            WebhookDeliveryRepository deliveryRepository,
            TenantAccessService tenantAccessService) {
        this.registrationRepository = registrationRepository;
        this.deliveryRepository = deliveryRepository;
        this.tenantAccessService = tenantAccessService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OPS_MAKER', 'ADMIN')")
    public WebhookRegistration register(@Valid @RequestBody WebhookRequest request, Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        String secret = "whsec_" + UUID.randomUUID().toString().replace("-", "");
        Instant now = Instant.now();
        WebhookRegistrationEntity entity = new WebhookRegistrationEntity(
                "WH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                tenantId,
                request.eventType(),
                request.targetUrl(),
                secret,
                principal.getName(),
                now
        );
        registrationRepository.save(entity);
        return new WebhookRegistration(
                entity.getWebhookId(),
                entity.getEventType(),
                entity.getTargetUrl(),
                entity.getCreatedAt().toString(),
                entity.getSigningSecret()
        );
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<WebhookRegistration> list(Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        return registrationRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(e -> new WebhookRegistration(
                        e.getWebhookId(),
                        e.getEventType(),
                        e.getTargetUrl(),
                        e.getCreatedAt().toString(),
                        null
                ))
                .toList();
    }

    @GetMapping("/deliveries")
    @PreAuthorize("isAuthenticated()")
    public List<WebhookDeliveryEntity> listDeliveries(Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        return deliveryRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    public record WebhookRequest(@NotBlank String eventType, @NotBlank String targetUrl) {}
    public record WebhookRegistration(
            String webhookId,
            String eventType,
            String targetUrl,
            String createdAt,
            String signingSecret) {}
}
