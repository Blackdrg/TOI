package com.finops.platform.connectors;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * ClickHouse / QuestDB time-series tick writer over HTTP TabSeparated/JSONEachRow.
 */
@Component
public class ClickHouseTickStore {

    private static final Logger log = LoggerFactory.getLogger(ClickHouseTickStore.class);

    private final boolean enabled;
    private final String endpointUrl;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public ClickHouseTickStore(
            @Value("${finops.connectors.timeseries.enabled:false}") boolean enabled,
            @Value("${finops.connectors.timeseries.url:http://localhost:8123}") String endpointUrl) {
        this.enabled = enabled;
        this.endpointUrl = endpointUrl;
    }

    public int writeTicks(List<TickRow> ticks) {
        if (ticks == null || ticks.isEmpty()) {
            return 0;
        }
        StringBuilder tsv = new StringBuilder();
        for (TickRow t : ticks) {
            tsv.append(t.instrumentId()).append('\t')
                    .append(t.source()).append('\t')
                    .append(t.price().toPlainString()).append('\t')
                    .append(t.eventTime().toString()).append('\n');
        }
        if (!enabled) {
            log.debug("Time-series connector disabled; formatted {} ticks for ClickHouse", ticks.size());
            return ticks.size();
        }
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl + "/?query=INSERT%20INTO%20market_ticks%20FORMAT%20TabSeparated"))
                    .POST(HttpRequest.BodyPublishers.ofString(tsv.toString()))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 300) {
                throw new IllegalStateException("ClickHouse insert failed: HTTP " + resp.statusCode() + " " + resp.body());
            }
            return ticks.size();
        } catch (Exception e) {
            throw new IllegalStateException("Failed writing ticks to ClickHouse: " + e.getMessage(), e);
        }
    }

    public record TickRow(String instrumentId, String source, BigDecimal price, Instant eventTime) {
    }
}
