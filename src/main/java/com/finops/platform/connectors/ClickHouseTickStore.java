package com.finops.platform.connectors;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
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
    private static final DateTimeFormatter CLICKHOUSE_TS_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneOffset.UTC);

    private final boolean enabled;
    private final String endpointUrl;
    private final String username;
    private final String password;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public ClickHouseTickStore(boolean enabled, String endpointUrl) {
        this(enabled, endpointUrl, "", "");
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ClickHouseTickStore(
            @Value("${finops.connectors.timeseries.enabled:false}") boolean enabled,
            @Value("${finops.connectors.timeseries.url:http://localhost:8123}") String endpointUrl,
            @Value("${finops.connectors.timeseries.username:${FINOPS_CLICKHOUSE_USER:}}") String username,
            @Value("${finops.connectors.timeseries.password:${FINOPS_CLICKHOUSE_PASSWORD:}}") String password) {
        this.enabled = enabled;
        this.endpointUrl = endpointUrl;
        this.username = username == null ? "" : username;
        this.password = password == null ? "" : password;
    }

    /**
     * Writes market ticks to ClickHouse. Note: {@code event_time} is formatted at
     * millisecond precision ({@code DateTime64(3, 'UTC')}); sub-millisecond
     * nanoseconds are truncated.
     */
    public int writeTicks(List<TickRow> ticks) {
        if (ticks == null || ticks.isEmpty()) {
            return 0;
        }
        if (!enabled) {
            log.debug("Time-series connector disabled; skipping write of {} ticks", ticks.size());
            return 0;
        }
        StringBuilder tsv = new StringBuilder();
        for (TickRow t : ticks) {
            tsv.append(escapeTsv(t.instrumentId())).append('\t')
                    .append(escapeTsv(t.source())).append('\t')
                    .append(t.price().toPlainString()).append('\t')
                    .append(CLICKHOUSE_TS_FORMAT.format(t.eventTime())).append('\n');
        }
        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl + "/?query=INSERT%20INTO%20market_ticks%20FORMAT%20TabSeparated"))
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(tsv.toString()));
            if (!username.isBlank()) {
                reqBuilder.header("X-ClickHouse-User", username);
                reqBuilder.header("X-ClickHouse-Key", password);
            }
            HttpResponse<String> resp = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 401 || resp.statusCode() == 403) {
                throw new IllegalStateException(
                        "ClickHouse authentication failed (HTTP " + resp.statusCode()
                                + "): check FINOPS_CLICKHOUSE_USER / FINOPS_CLICKHOUSE_PASSWORD");
            }
            if (resp.statusCode() >= 300) {
                throw new IllegalStateException("ClickHouse insert failed: HTTP " + resp.statusCode() + " " + resp.body());
            }
            return ticks.size();
        } catch (Exception e) {
            throw new IllegalStateException("Failed writing ticks to ClickHouse: " + e.getMessage(), e);
        }
    }

    private static String escapeTsv(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\t", "\\t")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    public record TickRow(String instrumentId, String source, BigDecimal price, Instant eventTime) {
    }
}
