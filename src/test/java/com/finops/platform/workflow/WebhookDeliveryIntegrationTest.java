package com.finops.platform.workflow;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WebhookDeliveryIntegrationTest {

    @Autowired
    private WebhookRegistrationRepository registrationRepository;

    @Autowired
    private WebhookDeliveryRepository deliveryRepository;

    @Autowired
    private WebhookDeliveryService deliveryService;

    @Test
    void deliversWithValidHmacAndEnforcesTenantIsolationAndDeadLettersOnRepeatedFailures() throws Exception {
        AtomicReference<String> receivedSig = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();
        AtomicInteger statusToReturn = new AtomicInteger(200);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            receivedSig.set(exchange.getRequestHeaders().getFirst("X-TOI-Signature-256"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int code = statusToReturn.get();
            byte[] resp = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(code, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String url = "http://127.0.0.1:" + port + "/hook";

            WebhookRegistrationEntity regA = new WebhookRegistrationEntity(
                    "WH-T1", "TENANT_A", "ORDER_FILLED", url, "secret-a", "ops_maker", Instant.now());
            WebhookRegistrationEntity regB = new WebhookRegistrationEntity(
                    "WH-T2", "TENANT_B", "ORDER_FILLED", url, "secret-b", "ops_maker", Instant.now());
            registrationRepository.save(regA);
            registrationRepository.save(regB);

            String payload = "{\"orderId\":\"ORD-1\",\"status\":\"FILLED\"}";
            deliveryService.enqueueEvent("TENANT_A", "ORDER_FILLED", payload);

            List<WebhookDeliveryEntity> tenantADeliveries = deliveryRepository.findByTenantIdOrderByCreatedAtDesc("TENANT_A");
            List<WebhookDeliveryEntity> tenantBDeliveries = deliveryRepository.findByTenantIdOrderByCreatedAtDesc("TENANT_B");
            assertThat(tenantADeliveries).hasSize(1);
            assertThat(tenantBDeliveries).isEmpty();

            WebhookDeliveryEntity delivery = tenantADeliveries.get(0);
            deliveryService.deliverOnce(delivery);

            assertThat(delivery.getStatus()).isEqualTo("DELIVERED");
            assertThat(delivery.getLastHttpStatus()).isEqualTo(200);
            assertThat(receivedBody.get()).isEqualTo(payload);
            assertThat(receivedSig.get()).isEqualTo("sha256=" + WebhookDeliveryService.computeHmacSha256("secret-a", payload));

            // Now test retry -> dead-letter on 500
            statusToReturn.set(500);
            deliveryService.enqueueEvent("TENANT_B", "ORDER_FILLED", payload);
            WebhookDeliveryEntity failing = deliveryRepository.findByTenantIdOrderByCreatedAtDesc("TENANT_B").get(0);
            for (int i = 0; i < 5; i++) {
                deliveryService.deliverOnce(failing);
            }
            assertThat(failing.getAttemptCount()).isEqualTo(5);
            assertThat(failing.getStatus()).isEqualTo("DEAD_LETTER");
            assertThat(failing.getLastHttpStatus()).isEqualTo(500);
        } finally {
            server.stop(0);
        }
    }
}
