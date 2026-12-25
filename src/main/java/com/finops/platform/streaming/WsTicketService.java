package com.finops.platform.streaming;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Issues short-lived, single-use WebSocket authentication tickets over authenticated HTTP
 * so browser clients never place credentials or tickets in WebSocket URLs or query strings.
 */
@Service
public class WsTicketService {

    private static final long DEFAULT_TTL_SECONDS = 30;
    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, TicketEntry> tickets = new ConcurrentHashMap<>();

    private record TicketEntry(String username, Instant expiresAt) {}

    public String issueTicket(String username) {
        return issueTicket(username, DEFAULT_TTL_SECONDS);
    }

    public String issueTicket(String username, long ttlSeconds) {
        purgeExpired();
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tickets.put(token, new TicketEntry(username, Instant.now().plusSeconds(ttlSeconds)));
        return token;
    }

    public int purgeExpired() {
        Instant now = Instant.now();
        int before = tickets.size();
        tickets.entrySet().removeIf(e -> !now.isBefore(e.getValue().expiresAt()));
        return Math.max(0, before - tickets.size());
    }

    public int activeTicketCount() {
        return tickets.size();
    }

    public Optional<String> consumeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return Optional.empty();
        }
        TicketEntry entry = tickets.remove(ticket);
        if (entry == null || !Instant.now().isBefore(entry.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(entry.username());
    }
}
