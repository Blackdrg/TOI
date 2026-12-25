package com.finops.platform.streaming;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StreamController {

    private static final Pattern SYMBOL_PATTERN = Pattern.compile("^[A-Z0-9._-]{1,16}$");
    private static final int MAX_PUBLISH_PER_SECOND = 100;

    private final DisruptorStreamEngine engine;
    private final WsTicketService wsTicketService;
    private Clock clock = Clock.systemUTC();
    private final Map<String, RateBucket> publishBuckets = new ConcurrentHashMap<>();

    void setClock(Clock clock) {
        this.clock = clock;
    }

    private static final class RateBucket {
        long windowSecond;
        final AtomicInteger count = new AtomicInteger(0);
    }

    public StreamController(DisruptorStreamEngine engine, WsTicketService wsTicketService) {
        this.engine = engine;
        this.wsTicketService = wsTicketService;
    }

    @PostMapping("/api/v1/stream/ws-ticket")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> issueWsTicket(Principal principal) {
        String actor = principal != null ? principal.getName() : "anonymous";
        if (!allowTicketIssue(actor)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "TOO_MANY_REQUESTS", "message", "WebSocket ticket rate limit exceeded"));
        }
        String ticket = wsTicketService.issueTicket(actor);
        return ResponseEntity.ok(Map.of("ticket", ticket, "expiresInSeconds", 30));
    }

    private final Map<String, RateBucket> ticketBuckets = new ConcurrentHashMap<>();

    private boolean allowTicketIssue(String actor) {
        long nowSec = clock.millis() / 1000L;
        RateBucket bucket = ticketBuckets.computeIfAbsent(actor, k -> new RateBucket());
        synchronized (bucket) {
            if (bucket.windowSecond != nowSec) {
                bucket.windowSecond = nowSec;
                bucket.count.set(0);
            }
            return bucket.count.incrementAndGet() <= 20;
        }
    }

    @GetMapping("/api/v1/stream/snapshot")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> snapshot() {
        return ResponseEntity.ok(Map.of(
                "seq", engine.getCurrentSeq(),
                "ticks", engine.getLatestSnapshots()
        ));
    }

    @GetMapping("/api/v1/stream/gap")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> gapRecovery(@RequestParam long sinceSeq) {
        return ResponseEntity.ok(Map.of(
                "seq", engine.getCurrentSeq(),
                "sinceSeq", sinceSeq,
                "ticks", engine.getTicksSince(sinceSeq)
        ));
    }

    @PostMapping("/api/v1/stream/publish")
    @PreAuthorize("hasRole('FEED_SERVICE')")
    public ResponseEntity<Map<String, Object>> publish(
            @RequestBody Map<String, Object> body, Principal principal) {
        String actor = principal != null ? principal.getName() : "anonymous";
        if (!allowPublish(actor)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "TOO_MANY_REQUESTS", "message", "Feed publish rate limit exceeded"));
        }

        Object rawSymbol = body.get("symbol");
        Object rawPrice = body.get("price");
        if (rawSymbol == null || rawPrice == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "BAD_REQUEST", "message", "symbol and price are required"));
        }

        String symbol = String.valueOf(rawSymbol).trim().toUpperCase();
        if (!SYMBOL_PATTERN.matcher(symbol).matches()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "BAD_REQUEST", "message", "Invalid symbol format"));
        }

        BigDecimal price;
        BigDecimal bid;
        BigDecimal ask;
        try {
            price = new BigDecimal(String.valueOf(rawPrice));
            bid = body.containsKey("bid")
                    ? new BigDecimal(String.valueOf(body.get("bid")))
                    : price.subtract(new BigDecimal("0.02"));
            ask = body.containsKey("ask")
                    ? new BigDecimal(String.valueOf(body.get("ask")))
                    : price.add(new BigDecimal("0.02"));
        } catch (NumberFormatException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "BAD_REQUEST", "message", "Invalid decimal price"));
        }

        if (price.compareTo(BigDecimal.ZERO) <= 0
                || bid.compareTo(BigDecimal.ZERO) <= 0
                || ask.compareTo(bid) < 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "BAD_REQUEST", "message", "Prices must be positive and ask >= bid"));
        }

        long seq = engine.publish(symbol, price, bid, ask, "LIVE");
        return ResponseEntity.ok(Map.of("seq", seq, "symbol", symbol, "source", "LIVE"));
    }

    private boolean allowPublish(String actor) {
        long nowSec = clock.millis() / 1000L;
        RateBucket bucket = publishBuckets.computeIfAbsent(actor, k -> new RateBucket());
        synchronized (bucket) {
            if (bucket.windowSecond != nowSec) {
                bucket.windowSecond = nowSec;
                bucket.count.set(0);
            }
            return bucket.count.incrementAndGet() <= MAX_PUBLISH_PER_SECOND;
        }
    }
}
