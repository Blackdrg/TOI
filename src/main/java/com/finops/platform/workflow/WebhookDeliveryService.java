package com.finops.platform.workflow;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class WebhookDeliveryService {

    private static final int MAX_ATTEMPTS = 5;

    private final WebhookRegistrationRepository registrationRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final HttpClient httpClient;

    public WebhookDeliveryService(
            WebhookRegistrationRepository registrationRepository,
            WebhookDeliveryRepository deliveryRepository) {
        this.registrationRepository = registrationRepository;
        this.deliveryRepository = deliveryRepository;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Transactional
    public void enqueueEvent(String tenantId, String eventType, String payloadJson) {
        List<WebhookRegistrationEntity> targets =
                registrationRepository.findByTenantIdAndEventTypeAndActiveTrue(tenantId, eventType);
        Instant now = Instant.now();
        for (WebhookRegistrationEntity reg : targets) {
            String sig = computeHmacSha256(reg.getSigningSecret(), payloadJson);
            WebhookDeliveryEntity delivery = new WebhookDeliveryEntity(
                    "WHD-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(),
                    reg.getWebhookId(),
                    tenantId,
                    eventType,
                    payloadJson,
                    sig,
                    now
            );
            deliveryRepository.save(delivery);
        }
    }

    @Scheduled(fixedDelayString = "${finops.webhooks.dispatch-interval-ms:5000}")
    @Transactional
    public void dispatchPendingDeliveries() {
        Instant now = Instant.now();
        List<WebhookDeliveryEntity> due = deliveryRepository.findByStatusInAndNextRetryAtLessThanEqual(
                List.of("PENDING", "RETRYING"), now);
        for (WebhookDeliveryEntity delivery : due) {
            deliverOnce(delivery);
        }
    }

    public void deliverOnce(WebhookDeliveryEntity delivery) {
        Instant now = Instant.now();
        delivery.setAttemptCount(delivery.getAttemptCount() + 1);
        delivery.setUpdatedAt(now);
        WebhookRegistrationEntity reg = registrationRepository.findById(delivery.getWebhookId()).orElse(null);
        if (reg == null || !reg.isActive()) {
            delivery.setStatus("DEAD_LETTER");
            delivery.setLastError("Webhook registration missing or inactive");
            deliveryRepository.save(delivery);
            return;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(reg.getTargetUrl()))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("X-TOI-Signature-256", "sha256=" + delivery.getSignatureHmac())
                    .header("X-TOI-Delivery-Id", delivery.getDeliveryId())
                    .header("X-TOI-Event-Type", delivery.getEventType())
                    .POST(HttpRequest.BodyPublishers.ofString(delivery.getPayloadJson()))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            delivery.setLastHttpStatus(resp.statusCode());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                delivery.setStatus("DELIVERED");
                delivery.setLastError(null);
                delivery.setNextRetryAt(null);
            } else {
                scheduleRetryOrDeadLetter(delivery, "HTTP " + resp.statusCode(), now);
            }
        } catch (Exception ex) {
            scheduleRetryOrDeadLetter(delivery, ex.getMessage(), now);
        }
        deliveryRepository.save(delivery);
    }

    private void scheduleRetryOrDeadLetter(WebhookDeliveryEntity delivery, String error, Instant now) {
        delivery.setLastError(error);
        if (delivery.getAttemptCount() >= MAX_ATTEMPTS) {
            delivery.setStatus("DEAD_LETTER");
            delivery.setNextRetryAt(null);
        } else {
            delivery.setStatus("RETRYING");
            long backoffSeconds = (long) Math.pow(2, delivery.getAttemptCount()) * 5L;
            delivery.setNextRetryAt(now.plusSeconds(backoffSeconds));
        }
    }

    public static String computeHmacSha256(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256", ex);
        }
    }
}
