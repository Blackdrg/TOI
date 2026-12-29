package com.finops.platform.connectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finops.platform.TestUserBootstrap;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class StageGConnectorsHardeningTest {

    @Autowired
    private OutboxService outboxService;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @Autowired
    private KafkaEventConsumer kafkaConsumer;

    @Test
    void sftpConnectorFailsWhenUnconfiguredAndDownloadsFromLocalSftpServer(@TempDir Path tempDir) throws Exception {
        var unconfigured = new SftpConnectorService("", 22, "", "", "");
        assertThat(unconfigured.isConfigured()).isFalse();
        assertThatThrownBy(() -> unconfigured.listFiles("/"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");

        Files.writeString(tempDir.resolve("custodian_positions.csv"), "ISIN,US0378331005,100\n");

        SshServer sshd = SshServer.setUpDefaultServer();
        sshd.setPort(0);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(tempDir.resolve("hostkey.ser")));
        sshd.setPasswordAuthenticator((user, pass, session) -> "sftpuser".equals(user) && "sftppass".equals(pass));
        sshd.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        sshd.setFileSystemFactory(new VirtualFileSystemFactory(tempDir));
        sshd.start();

        try {
            var unverified = new SftpConnectorService("127.0.0.1", sshd.getPort(), "sftpuser", "", "sftppass");
            assertThatThrownBy(() -> unverified.listFiles("."))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("FINOPS_SFTP_HOST_KEY_SHA256");

            var keyPair = sshd.getKeyPairProvider().loadKeys(null).iterator().next();
            String fingerprint = org.apache.sshd.common.config.keys.KeyUtils.getFingerPrint(
                    org.apache.sshd.common.digest.BuiltinDigests.sha256, keyPair.getPublic());
            var client = new SftpConnectorService("127.0.0.1", sshd.getPort(), "sftpuser", "", "sftppass", fingerprint);
            assertThat(client.isConfigured()).isTrue();
            List<String> files = client.listFiles(".");
            assertThat(files).contains("custodian_positions.csv");
            byte[] content = client.downloadFile("custodian_positions.csv");
            assertThat(new String(content, StandardCharsets.UTF_8)).contains("US0378331005");
        } finally {
            sshd.stop(true);
        }
    }

    @Test
    void outboxPublishesRetriesAndDeadLettersAndClickHouseReceivesTicks() throws Exception {
        // 1. Outbox fails closed when Kafka is disabled/unconfigured (no silent PUBLISHED)
        OutboxEvent ev = outboxService.enqueue("finops.trades", "T-OUT-1", "{\"tradeId\":\"T-OUT-1\"}");
        assertThat(ev.getStatus()).isEqualTo("PENDING");
        int published = outboxService.dispatchPending();
        assertThat(published).isZero();
        OutboxEvent afterAttempt = outboxRepository.findById(ev.getEventId()).orElseThrow();
        assertThat(afterAttempt.getStatus()).isEqualTo("PENDING");
        assertThat(afterAttempt.getRetryCount()).isEqualTo(1);

        // 2. Outbox retry -> DEAD_LETTER after maxRetries
        OutboxEvent failEv = new OutboxEvent("FAIL-1", "finops.trades", "K", "P", Instant.now());
        failEv.recordFailure("Broker down", 2, Instant.now());
        assertThat(failEv.getStatus()).isEqualTo("PENDING");
        failEv.recordFailure("Broker still down", 2, Instant.now());
        assertThat(failEv.getStatus()).isEqualTo("DEAD_LETTER");

        // 3. Kafka consumer DLQ routing fails closed when Kafka is disabled
        assertThatThrownBy(() -> kafkaConsumer.processWithDlq("finops.inbound", "K1", "BAD_JSON", msg -> {
            throw new IllegalArgumentException("Malformed payload");
        })).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Kafka connector is disabled");

        // 4. Local ClickHouse HTTP server simulator
        AtomicReference<String> receivedBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/", exchange -> {
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, 0);
            exchange.close();
        });
        server.start();
        try {
            var ch = new ClickHouseTickStore(true, "http://127.0.0.1:" + server.getAddress().getPort());
            int written = ch.writeTicks(List.of(new ClickHouseTickStore.TickRow(
                    "INST-AAPL", "PRIMARY_EXCHANGE", new BigDecimal("195.50"), Instant.parse("2026-12-16T15:00:00Z"))));
            assertThat(written).isEqualTo(1);
            assertThat(receivedBody.get()).contains("INST-AAPL\tPRIMARY_EXCHANGE\t195.50");
        } finally {
            server.stop(0);
        }
    }
}
