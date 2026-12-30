package com.finops.platform.streaming;

import com.finops.platform.security.PlatformUser;
import com.finops.platform.security.TenantAccessService;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class MarketStreamWebSocketHandler extends TextWebSocketHandler {

    private static final int MAX_UNAUTH_PER_IP = 5;
    private static final int MAX_UNAUTH_TOTAL = 50;
    private static final int MAX_MESSAGE_BYTES = 4096;
    private static final int MAX_MESSAGES_PER_SOCKET = 100;

    private final DisruptorStreamEngine engine;
    private final TenantAccessService tenantAccessService;
    private final WsTicketService wsTicketService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    private final Map<String, PlatformUser> authenticatedUsers = new ConcurrentHashMap<>();
    private final Map<String, String> unauthSessionIps = new ConcurrentHashMap<>();
    private final Map<String, Integer> unauthIpCounts = new ConcurrentHashMap<>();
    private final Map<String, RateBucket> messageBuckets = new ConcurrentHashMap<>();
    private final Map<String, Consumer<DisruptorStreamEngine.TickSnapshot>> sessionListeners = new ConcurrentHashMap<>();

    private static final class RateBucket {
        long windowSecond;
        int count;
    }
    private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ws-heartbeat");
        t.setDaemon(true);
        return t;
    });

    public MarketStreamWebSocketHandler(
            DisruptorStreamEngine engine,
            TenantAccessService tenantAccessService,
            WsTicketService wsTicketService) {
        this.engine = engine;
        this.tenantAccessService = tenantAccessService;
        this.wsTicketService = wsTicketService;
        this.heartbeatScheduler.scheduleAtFixedRate(this::sendHeartbeats, 15, 15, TimeUnit.SECONDS);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        session.setTextMessageSizeLimit(MAX_MESSAGE_BYTES);
        Principal principal = session.getPrincipal();
        if (principal != null) {
            authenticateAndSubscribe(session, principal.getName());
            return;
        }
        String ip = session.getRemoteAddress() != null && session.getRemoteAddress().getAddress() != null
                ? session.getRemoteAddress().getAddress().getHostAddress()
                : "unknown";
        if (unauthSessionIps.size() >= MAX_UNAUTH_TOTAL || unauthIpCounts.getOrDefault(ip, 0) >= MAX_UNAUTH_PER_IP) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Too many unauthenticated WebSocket connections"));
            return;
        }
        unauthSessionIps.put(session.getId(), ip);
        unauthIpCounts.merge(ip, 1, Integer::sum);

        // Otherwise wait for first-message one-time ticket auth: {"type":"auth","ticket":"..."}
        heartbeatScheduler.schedule(() -> {
            if (!authenticatedUsers.containsKey(session.getId()) && session.isOpen()) {
                try {
                    session.close(CloseStatus.POLICY_VIOLATION.withReason("Authentication timeout"));
                } catch (IOException ignored) {
                }
            }
        }, 5, TimeUnit.SECONDS);
    }

    private void authenticateAndSubscribe(WebSocketSession session, String username) throws IOException {
        PlatformUser user;
        try {
            user = tenantAccessService.requireUser(username);
        } catch (Exception ex) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Tenant entitlement required"));
            return;
        }

        authenticatedUsers.put(session.getId(), user);
        String ip = unauthSessionIps.remove(session.getId());
        if (ip != null) {
            unauthIpCounts.computeIfPresent(ip, (k, v) -> v > 1 ? v - 1 : null);
        }
        sessions.add(session);

        Map<String, DisruptorStreamEngine.TickSnapshot> entitledSnapshots = new ConcurrentHashMap<>();
        engine.getLatestSnapshots().forEach((sym, snap) -> {
            if (isSymbolEntitled(user, sym)) {
                entitledSnapshots.put(sym, snap);
            }
        });

        sendJson(session, Map.of(
                "type", "snapshot",
                "seq", engine.getCurrentSeq(),
                "ticks", entitledSnapshots
        ));

        Consumer<DisruptorStreamEngine.TickSnapshot> listener = tick -> {
            if (isSymbolEntitled(user, tick.symbol())) {
                sendJson(session, Map.of(
                        "type", "tick",
                        "seq", tick.seq(),
                        "tick", tick
                ));
            }
        };
        sessionListeners.put(session.getId(), listener);
        engine.addListener(listener);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if (message.getPayloadLength() > MAX_MESSAGE_BYTES) {
            session.close(CloseStatus.TOO_BIG_TO_PROCESS.withReason("Message too large"));
            return;
        }
        long nowSec = System.currentTimeMillis() / 1000L;
        RateBucket bucket = messageBuckets.computeIfAbsent(session.getId(), k -> new RateBucket());
        boolean allowed;
        synchronized (bucket) {
            if (bucket.windowSecond != nowSec) {
                bucket.windowSecond = nowSec;
                bucket.count = 0;
            }
            allowed = ++bucket.count <= MAX_MESSAGES_PER_SOCKET;
        }
        if (!allowed) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Message rate limit exceeded"));
            return;
        }
        JsonNode node = objectMapper.readTree(message.getPayload());
        String type = node.path("type").asText("");

        if (!authenticatedUsers.containsKey(session.getId())) {
            if ("auth".equals(type)) {
                String ticket = node.path("ticket").asText("");
                Optional<String> username = wsTicketService.consumeTicket(ticket);
                if (username.isPresent()) {
                    authenticateAndSubscribe(session, username.get());
                    return;
                }
            }
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Invalid or expired WebSocket ticket"));
            return;
        }

        PlatformUser user = authenticatedUsers.get(session.getId());
        if ("gap".equals(type) && node.has("sinceSeq")) {
            long sinceSeq = node.get("sinceSeq").asLong(0);
            sendJson(session, Map.of(
                    "type", "gap",
                    "seq", engine.getCurrentSeq(),
                    "sinceSeq", sinceSeq,
                    "ticks", engine.getTicksSince(sinceSeq).stream()
                            .filter(t -> isSymbolEntitled(user, t.symbol()))
                            .toList()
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
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        cleanupSession(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cleanupSession(session);
    }

    private void cleanupSession(WebSocketSession session) {
        sessions.remove(session);
        authenticatedUsers.remove(session.getId());
        messageBuckets.remove(session.getId());
        String ip = unauthSessionIps.remove(session.getId());
        if (ip != null) {
            unauthIpCounts.computeIfPresent(ip, (k, v) -> v > 1 ? v - 1 : null);
        }
        Consumer<DisruptorStreamEngine.TickSnapshot> listener = sessionListeners.remove(session.getId());
        if (listener != null) {
            engine.removeListener(listener);
        }
    }

    public static boolean isSymbolEntitled(PlatformUser user, String symbol) {
        if (user == null || symbol == null) {
            return false;
        }
        if (symbol.startsWith("RESTRICTED_")) {
            String roles = user.getRoles() != null ? user.getRoles() : "";
            return roles.contains("ADMIN") || roles.contains("COMPLIANCE_OFFICER");
        }
        return true;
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
