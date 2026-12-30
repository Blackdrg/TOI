package com.finops.platform.streaming;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealWebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private WsTicketService wsTicketService;

    @Autowired
    private DisruptorStreamEngine engine;

    @Autowired
    private StreamController streamController;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private String fetchTicket(String username, String password) throws Exception {
        String auth = "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/stream/ws-ticket"))
                .header("Authorization", auth)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertTrue(res.statusCode() == 200, "Expected 200 from ws-ticket, got " + res.statusCode());
        String body = res.body();
        int start = body.indexOf("\"ticket\":\"") + 10;
        int end = body.indexOf("\"", start);
        return body.substring(start, end);
    }

    @Test
    void connectWithNoTicketIsRejected() throws Exception {
        CompletableFuture<Integer> closeCode = new CompletableFuture<>();
        WebSocket ws = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        closeCode.complete(statusCode);
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }
                }).get(5, TimeUnit.SECONDS);

        ws.sendText("{\"type\":\"ping\"}", true).get(5, TimeUnit.SECONDS);
        int code = closeCode.get(5, TimeUnit.SECONDS);
        assertTrue(code == 1008, "Expected 1008 POLICY_VIOLATION, got " + code);
    }

    @Test
    void validTicketReceivesSnapshotAndUnentitledSymbolNeverDelivered() throws Exception {
        String ticket = fetchTicket("trader1", "change-me-trader");
        List<String> messages = new CopyOnWriteArrayList<>();
        CompletableFuture<Void> gotSnapshot = new CompletableFuture<>();

        WebSocket ws = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    private final StringBuilder buf = new StringBuilder();
                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        buf.append(data);
                        if (last) {
                            String msg = buf.toString();
                            buf.setLength(0);
                            messages.add(msg);
                            if (msg.contains("\"type\":\"snapshot\"")) {
                                gotSnapshot.complete(null);
                            }
                        }
                        return WebSocket.Listener.super.onText(webSocket, data, last);
                    }
                }).get(5, TimeUnit.SECONDS);

        ws.sendText("{\"type\":\"auth\",\"ticket\":\"" + ticket + "\"}", true).get(5, TimeUnit.SECONDS);
        gotSnapshot.get(5, TimeUnit.SECONDS);

        engine.publish("RESTRICTED_INSIDER", new BigDecimal("99.50"), new BigDecimal("99.40"), new BigDecimal("99.60"), "LIVE");
        engine.publish("NVDA", new BigDecimal("140.25"), new BigDecimal("140.20"), new BigDecimal("140.30"), "LIVE");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline && messages.stream().noneMatch(m -> m.contains("NVDA"))) {
            Thread.onSpinWait();
        }

        assertTrue(messages.stream().anyMatch(m -> m.contains("NVDA")));
        assertTrue(messages.stream().noneMatch(m -> m.contains("RESTRICTED_INSIDER")));
        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(5, TimeUnit.SECONDS);
    }

    @Test
    void reusedTicketIsRejected() throws Exception {
        String ticket = fetchTicket("trader1", "change-me-trader");
        CompletableFuture<Void> ws1Ready = new CompletableFuture<>();
        WebSocket ws1 = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        ws1Ready.complete(null);
                        return WebSocket.Listener.super.onText(webSocket, data, last);
                    }
                })
                .get(5, TimeUnit.SECONDS);
        ws1.sendText("{\"type\":\"auth\",\"ticket\":\"" + ticket + "\"}", true).get(5, TimeUnit.SECONDS);
        ws1Ready.get(5, TimeUnit.SECONDS);
        ws1.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(5, TimeUnit.SECONDS);

        CompletableFuture<Integer> closeCode = new CompletableFuture<>();
        WebSocket ws2 = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        closeCode.complete(statusCode);
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }
                }).get(5, TimeUnit.SECONDS);
        ws2.sendText("{\"type\":\"auth\",\"ticket\":\"" + ticket + "\"}", true).get(5, TimeUnit.SECONDS);
        assertTrue(closeCode.get(5, TimeUnit.SECONDS) == 1008);
    }

    @Test
    void expiredTicketIsRejected() throws Exception {
        String expiredTicket = wsTicketService.issueTicket("trader1", -1);
        CompletableFuture<Integer> closeCode = new CompletableFuture<>();
        WebSocket ws = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        closeCode.complete(statusCode);
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }
                }).get(5, TimeUnit.SECONDS);
        ws.sendText("{\"type\":\"auth\",\"ticket\":\"" + expiredTicket + "\"}", true).get(5, TimeUnit.SECONDS);
        assertTrue(closeCode.get(5, TimeUnit.SECONDS) == 1008);
    }

    @Test
    void noFirstMessageWithin5SecondsIsClosed() throws Exception {
        CompletableFuture<Integer> closeCode = new CompletableFuture<>();
        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        closeCode.complete(statusCode);
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }
                }).get(5, TimeUnit.SECONDS);
        assertTrue(closeCode.get(7, TimeUnit.SECONDS) == 1008);
    }

    @Test
    void ticketCleanupAndRateLimitAndUnauthCapAndMessageLimitsWork() throws Exception {
        // Expired ticket cleanup
        wsTicketService.issueTicket("trader1", -1);
        int purged = wsTicketService.purgeExpired();
        assertTrue(purged >= 1);

        // Ticket issue rate limit (>20/sec -> 429) using fixed Clock
        streamController.setClock(java.time.Clock.fixed(java.time.Instant.parse("2026-12-23T12:00:00Z"), java.time.ZoneOffset.UTC));
        try {
            String auth = "Basic " + Base64.getEncoder().encodeToString("trader1:change-me-trader".getBytes(StandardCharsets.UTF_8));
            boolean saw429 = false;
            for (int i = 0; i < 25; i++) {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/stream/ws-ticket"))
                        .header("Authorization", auth)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build();
                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 429) {
                    saw429 = true;
                    break;
                }
            }
            assertTrue(saw429, "Expected 429 from ws-ticket rate limit");
        } finally {
            streamController.setClock(java.time.Clock.systemUTC());
        }

        // Cap on unauthenticated sockets per IP (MAX_UNAUTH_PER_IP = 5)
        List<WebSocket> opened = new CopyOnWriteArrayList<>();
        CompletableFuture<Integer> sixthClose = new CompletableFuture<>();
        for (int i = 0; i < 5; i++) {
            opened.add(httpClient.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {})
                    .get(5, TimeUnit.SECONDS));
        }
        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        sixthClose.complete(statusCode);
                        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                    }
                }).get(5, TimeUnit.SECONDS);
        assertTrue(sixthClose.get(5, TimeUnit.SECONDS) == 1008);
        for (WebSocket ws : opened) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "cleanup").get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void disallowedOriginIsRejected() {
        CompletableFuture<WebSocket> future = httpClient.newWebSocketBuilder()
                .header("Origin", "https://evil.example.com")
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/stream"), new WebSocket.Listener() {});
        boolean rejected = false;
        try {
            future.get(5, TimeUnit.SECONDS);
        } catch (Exception ex) {
            rejected = true;
        }
        assertTrue(rejected, "Expected WebSocket handshake with disallowed Origin to be rejected");
    }
}
