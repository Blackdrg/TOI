package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.connectors.ClickHouseTickStore;
import com.finops.platform.connectors.SftpConnectorService;
import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.PlatformUserRepository;
import com.sun.net.httpserver.HttpServer;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestUserBootstrap.class)
class Batch2SecurityAuditTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlatformUserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void f06_sftpRejectsUntrustedHostKeyAndPathTraversal(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ok.csv"), "ISIN,US0378331005,100\n");
        SshServer sshd = SshServer.setUpDefaultServer();
        sshd.setPort(0);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(tempDir.resolve("hostkey.ser")));
        sshd.setPasswordAuthenticator((u, p, s) -> "sftpuser".equals(u) && "sftppass".equals(p));
        sshd.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        sshd.setFileSystemFactory(new VirtualFileSystemFactory(tempDir));
        sshd.start();

        try {
            var sftp = new SftpConnectorService("127.0.0.1", sshd.getPort(), "sftpuser", "", "sftppass");
            // Path traversal must be rejected before connecting
            assertThatThrownBy(() -> sftp.downloadFile("../etc/passwd"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> sftp.listFiles("..\\outside"))
                    .isInstanceOf(IllegalArgumentException.class);
            // Untrusted host key must be rejected when pinned key mismatches
            var pinnedWrong = new SftpConnectorService(
                    "127.0.0.1", sshd.getPort(), "sftpuser", "", "sftppass", "SHA256:WRONG_KEY_FINGERPRINT");
            assertThatThrownBy(() -> pinnedWrong.listFiles("."))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("host key");
        } finally {
            sshd.stop(true);
        }
    }

    @Test
    void f09_clickHouseReturnsZeroWhenDisabledAndEscapesTsvInjection() throws Exception {
        var disabledStore = new ClickHouseTickStore(false, "http://localhost:8123");
        int count = disabledStore.writeTicks(List.of(
                new ClickHouseTickStore.TickRow("INST-AAPL", "EXCH", new BigDecimal("195.0"), Instant.now())));
        assertThat(count).isZero();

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
            ch.writeTicks(List.of(new ClickHouseTickStore.TickRow(
                    "INST\tINJECT\nROW", "SRC\r\nTAB", new BigDecimal("100.0"), Instant.parse("2026-12-17T10:00:00Z"))));
            String body = receivedBody.get();
            // Must be a single TSV line with escaped \t, \n, \r
            assertThat(body.trim().split("\n")).hasSize(1);
            assertThat(body).contains("INST\\tINJECT\\nROW\tSRC\\r\\nTAB");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void f10_restrictsActuatorMetricsToPrivilegedRolesAndLocksOutBruteForce() throws Exception {
        // Non-privileged TRADER must get 403 on /actuator/metrics (and /actuator/prometheus if exposed)
        mockMvc.perform(get("/actuator/metrics").with(httpBasic("trader1", "change-me-trader")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/metrics").with(httpBasic("admin1", "change-me-admin")))
                .andExpect(status().isOk());

        // Brute-force lockout after 5 bad attempts blocks even valid credentials
        Instant now = Instant.now();
        if (!userRepository.existsById("bf_user")) {
            userRepository.save(new PlatformUser(
                    "bf_user", passwordEncoder.encode("realpass"), "TRADER", "TENANT-1", true,
                    new BitemporalTimestamp(now, now)));
        }
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/v1/execution/kill-switch/status").with(httpBasic("bf_user", "wrongpass")))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(get("/api/v1/execution/kill-switch/status").with(httpBasic("bf_user", "realpass")))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void f15_dataQualityRejectsOversizedIngestPayload() throws Exception {
        String huge = "ISIN,US0378331005,2026-12-17T10:00:00Z,100.0\n".repeat(60_000); // > 2 MB
        mockMvc.perform(post("/api/v1/data-quality/ingest")
                        .with(httpBasic("ops_maker", "change-me-maker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceName\":\"SRC\",\"format\":\"CSV\",\"fileName\":\"huge.csv\",\"content\":\""
                                + huge.replace("\n", "\\n") + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
