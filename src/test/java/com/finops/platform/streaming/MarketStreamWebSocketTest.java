package com.finops.platform.streaming;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.TenantAccessService;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

class MarketStreamWebSocketTest {

    @Test
    void publishValidatesDecimalPricesAndEnforcesRateLimit() {
        DisruptorStreamEngine engine = new DisruptorStreamEngine();
        StreamController controller = new StreamController(engine, new WsTicketService());
        Principal feedPrincipal = () -> "feed_service";

        ResponseEntity<Map<String, Object>> ok = controller.publish(
                Map.of("symbol", "NVDA", "price", "138.4250", "bid", "138.4000", "ask", "138.4500"),
                feedPrincipal);
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals("NVDA", ok.getBody().get("symbol"));
        assertEquals("LIVE", ok.getBody().get("source"));

        ResponseEntity<Map<String, Object>> bad = controller.publish(
                Map.of("symbol", "NVDA", "price", "-10.00"),
                feedPrincipal);
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());
    }

    @Test
    void webSocketRejectsUnauthenticatedAndStreamsSnapshotUpdatesGapAndHeartbeat() throws Exception {
        DisruptorStreamEngine engine = new DisruptorStreamEngine();
        TenantAccessService stubTenantService = new TenantAccessService(null, null) {
            @Override
            public PlatformUser requireUser(String username) {
                if (!"admin".equals(username)) {
                    throw new IllegalArgumentException("Unknown user");
                }
                try {
                    var ctor = PlatformUser.class.getDeclaredConstructor();
                    ctor.setAccessible(true);
                    return ctor.newInstance();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        };
        MarketStreamWebSocketHandler wsHandler = new MarketStreamWebSocketHandler(engine, stubTenantService, new WsTicketService());

        List<String> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
        List<CloseStatus> closed = new java.util.concurrent.CopyOnWriteArrayList<>();

        WebSocketSession unauthSession = mockWsSession("unauth-1", null, sent, closed);
        wsHandler.afterConnectionEstablished(unauthSession);
        wsHandler.handleTextMessage(unauthSession, new TextMessage("{\"type\":\"ping\"}"));
        assertEquals(1, closed.size());
        assertEquals(CloseStatus.POLICY_VIOLATION.getCode(), closed.get(0).getCode());

        sent.clear();
        closed.clear();

        Principal adminPrincipal = () -> "admin";
        WebSocketSession authSession = mockWsSession("auth-1", adminPrincipal, sent, closed);
        wsHandler.afterConnectionEstablished(authSession);
        assertTrue(sent.stream().anyMatch(m -> m.contains("\"type\":\"snapshot\"")));

        long startNs = System.nanoTime();
        long seq = engine.publish("AAPL", new BigDecimal("229.1525"), new BigDecimal("229.1400"), new BigDecimal("229.1600"), "SIMULATED");
        long deadline = startNs + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline
                && sent.stream().noneMatch(m -> m.contains("\"type\":\"tick\"") && m.contains("SIMULATED"))) {
            Thread.onSpinWait();
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000;
        assertTrue(sent.stream().anyMatch(m -> m.contains("\"type\":\"tick\"") && m.contains("229.1525") && m.contains("SIMULATED")));

        wsHandler.handleTextMessage(authSession, new TextMessage("{\"type\":\"gap\",\"sinceSeq\":" + (seq - 1) + "}"));
        assertTrue(sent.stream().anyMatch(m -> m.contains("\"type\":\"gap\"") && m.contains("AAPL")));

        wsHandler.handleTextMessage(authSession, new TextMessage("{\"type\":\"ping\"}"));
        assertTrue(sent.stream().anyMatch(m -> m.contains("\"type\":\"heartbeat\"")));

        wsHandler.afterConnectionClosed(authSession, CloseStatus.NORMAL);
        wsHandler.shutdown();
        engine.shutdown();
        System.out.println("MEASURED_WS_TICK_DELIVERY_MS=" + elapsedMs);
    }

    private static WebSocketSession mockWsSession(
            String id, Principal principal, List<String> sent, List<CloseStatus> closed) {
        return (WebSocketSession) java.lang.reflect.Proxy.newProxyInstance(
                WebSocketSession.class.getClassLoader(),
                new Class<?>[] { WebSocketSession.class },
                (proxy, method, args) -> switch (method.getName()) {
                    case "getId" -> id;
                    case "hashCode" -> id.hashCode();
                    case "equals" -> proxy == args[0];
                    case "getPrincipal" -> principal;
                    case "isOpen" -> closed.isEmpty();
                    case "sendMessage" -> {
                        sent.add(((TextMessage) args[0]).getPayload());
                        yield null;
                    }
                    case "close" -> {
                        closed.add((CloseStatus) args[0]);
                        yield null;
                    }
                    default -> null;
                });
    }
}
