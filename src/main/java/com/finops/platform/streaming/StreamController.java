package com.finops.platform.streaming;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;

@RestController
public class StreamController {

    private final DisruptorStreamEngine engine;

    public StreamController(DisruptorStreamEngine engine) {
        this.engine = engine;
    }

    @GetMapping("/api/v1/stream/snapshot")
    public ResponseEntity<Map<String, Object>> snapshot() {
        return ResponseEntity.ok(Map.of(
                "seq", engine.getCurrentSeq(),
                "ticks", engine.getLatestSnapshots()
        ));
    }

    @PostMapping("/api/v1/stream/publish")
    public ResponseEntity<Map<String, Object>> publish(@RequestBody Map<String, Object> body) {
        String symbol = String.valueOf(body.getOrDefault("symbol", "NVDA"));
        double price = Double.parseDouble(String.valueOf(body.getOrDefault("price", "138.42")));
        double bid = Double.parseDouble(String.valueOf(body.getOrDefault("bid", String.valueOf(price - 0.02))));
        double ask = Double.parseDouble(String.valueOf(body.getOrDefault("ask", String.valueOf(price + 0.02))));
        long seq = engine.publish(symbol, price, bid, ask);
        return ResponseEntity.ok(Map.of("seq", seq, "symbol", symbol));
    }

    @GetMapping(value = "/ws/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() throws IOException {
        SseEmitter emitter = new SseEmitter(30_000L);
        emitter.send(SseEmitter.event()
                .name("snapshot")
                .data(Map.of("seq", engine.getCurrentSeq(), "ticks", engine.getLatestSnapshots())));
        emitter.complete();
        return emitter;
    }
}
