package com.finops.platform.streaming;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.finops.platform.security.TenantAccessService;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class MarketStreamWebSocketHandler extends TextWebSocketHandler {

    private final DisruptorStreamEngine engine;
    private final TenantAccessService tenantAccessService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    private final Map<String, Consumer<DisruptorStreamEngine.TickSnapshot>> sessionListeners = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ws-heartbeat");
        t.setDaemon(true);
        return t;
    });

    public MarketStreamWebSocketHandler(
            DisruptorStreamEngine engine,
            TenantAccessService tenantAccessService) {
        this.engine = engine;
        this.tenantAccessService = tenantAccessService;
        this.heartbeatScheduler.scheduleAtFixedRate(this::sendHeartbeats, 15, 15, TimeUnit.SECONDS);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Principal principal = session.getPrincipal();
        if (principal == null) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Authentication required"));
            return;
        }
        try {
            tenantAccessService.requireUser(principal.getName());
        } catch (Exception ex) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Tenant entitlement required"));
            return;
        }

        sessions.add(session);
        sendJson(session, Map.of(
                "type", "snapshot",
                "seq", engine.getCurrentSeq(),
                "ticks", engine.getLatestSnapshots()
        ));

        Consumer<DisruptorStreamEngine.TickSnapshot> listener = tick -> sendJson(session, Map.of(
                "type", "tick",
                "seq", tick.seq(),
                "tick", tick
        ));
        sessionListeners.put(session.getId(), listener);
        engine.addListener(listener);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        JsonNode node = objectMapper.readTree(message.getPayload());
        String type = node.path("type").asText("");
        if ("gap".equals(type) && node.has("sinceSeq")) {
            long sinceSeq = node.get("sinceSeq").asLong(0);
            sendJson(session, Map.of(
                    "type", "gap",
                    "seq", engine.getCurrentSeq(),
                    "sinceSeq", sinceSeq,
                    "ticks", engine.getTicksSince(sinceSeq)
            ));
        } else if ("ping".equals(type)) {
            sendJson(session, Map.of(
                    "type", "heartbeat",
                    "seq", engine.getCurrentSeq(),
                    "timestampMs", System.currentTimeMillis()
            ));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        Consumer<DisruptorStreamEngine.TickSnapshot> listener = sessionListeners.remove(session.getId());
        if (listener != null) {
            engine.removeListener(listener);
        }
    }

    private void sendHeartbeats() {
        Map<String, Object> hb = Map.of(
                "type", "heartbeat",
                "seq", engine.getCurrentSeq(),
                "timestampMs", System.currentTimeMillis()
        );
        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                sendJson(session, hb);
            }
        }
    }

    private void sendJson(WebSocketSession session, Object payload) {
        if (!session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            }
        } catch (IOException ignored) {
        }
    }

    @PreDestroy
    public void shutdown() {
        heartbeatScheduler.shutdownNow();
    }
}
