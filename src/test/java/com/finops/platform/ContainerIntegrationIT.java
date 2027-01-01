package com.finops.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.connectors.ClickHouseTickStore;
import com.finops.platform.connectors.KafkaEventPublisher;
import com.finops.platform.connectors.SftpConnectorService;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.clickhouse.ClickHouseContainer;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Tag("containers")
@Testcontainers
class ContainerIntegrationIT {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    private static final String CH_TEST_PASS = "ch-" + UUID.randomUUID();

    @Container
    static final ClickHouseContainer CLICKHOUSE = new ClickHouseContainer(
            DockerImageName.parse("clickhouse/clickhouse-server:24.8-alpine"))
            .withUsername("finops_ch")
            .withPassword(CH_TEST_PASS)
            .withEnv("CLICKHOUSE_USER", "finops_ch")
            .withEnv("CLICKHOUSE_PASSWORD", CH_TEST_PASS);

    @Container
    static final GenericContainer<?> SFTP = new GenericContainer<>(
            DockerImageName.parse("atmoz/sftp:alpine"))
            .withExposedPorts(22)
            .withCommand("finops:finopspass:1001:::upload");

    @Test
    void kafkaContainerPublishesAndConsumesRealEvent() {
        Map<String, Object> prodProps = Map.of(
                org.apache.kafka.clients.producer.ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                org.apache.kafka.clients.producer.ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                org.apache.kafka.common.serialization.StringSerializer.class,
                org.apache.kafka.clients.producer.ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                org.apache.kafka.common.serialization.StringSerializer.class);
        KafkaTemplate<String, String> template = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(prodProps));
        KafkaEventPublisher publisher = new KafkaEventPublisher(true, template);

        String topic = "finops.trades." + UUID.randomUUID();
        publisher.publish(topic, "TRD-KAFKA-1", "{\"tradeId\":\"TRD-KAFKA-1\"}");

        Map<String, Object> consProps = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "finops-it-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consProps)) {
            consumer.subscribe(List.of(topic));
            var records = consumer.poll(Duration.ofSeconds(10));
            assertThat(records.count()).isGreaterThanOrEqualTo(1);
            assertThat(records.iterator().next().value()).contains("TRD-KAFKA-1");
        }
    }

    @Test
    void clickHouseContainerStoresAndQueriesMarketTicks() throws Exception {
        String httpUrl = "http://" + CLICKHOUSE.getHost() + ":" + CLICKHOUSE.getMappedPort(8123);
        String chUser = CLICKHOUSE.getUsername();
        String chPass = CLICKHOUSE.getPassword();
        HttpClient http = HttpClient.newHttpClient();
        http.send(HttpRequest.newBuilder(URI.create(httpUrl + "/?query=" +
                        java.net.URLEncoder.encode(
                                "CREATE TABLE IF NOT EXISTS market_ticks (instrument_id String, source String, price Decimal64(8), event_time DateTime64(3, 'UTC')) ENGINE = MergeTree() ORDER BY (instrument_id, event_time)",
                                StandardCharsets.UTF_8)))
                .header("X-ClickHouse-User", chUser)
                .header("X-ClickHouse-Key", chPass)
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());

        Instant expectedTime = Instant.parse("2026-12-21T07:18:41.344Z");
        ClickHouseTickStore store = new ClickHouseTickStore(true, httpUrl, chUser, chPass);
        int written = store.writeTicks(List.of(
                new ClickHouseTickStore.TickRow("INST-AAPL", "PRIMARY_EXCHANGE", new BigDecimal("195.25"), expectedTime)));
        assertThat(written).isEqualTo(1);

        var resp = http.send(HttpRequest.newBuilder(URI.create(httpUrl + "/?query=" +
                        java.net.URLEncoder.encode("SELECT toUnixTimestamp64Milli(event_time) FROM market_ticks WHERE instrument_id='INST-AAPL'", StandardCharsets.UTF_8)))
                .header("X-ClickHouse-User", chUser)
                .header("X-ClickHouse-Key", chPass)
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(200);
        assertThat(resp.body().trim()).isEqualTo(String.valueOf(expectedTime.toEpochMilli()));
    }

    @Test
    void sftpContainerListsAndDownloadsUploadedFile() throws Exception {
        SFTP.copyFileToContainer(
                org.testcontainers.images.builder.Transferable.of("ISIN,US0378331005,2026-12-17T10:00:00Z,195.50\n"),
                "/home/finops/upload/prices.csv");

        var keyRes = SFTP.execInContainer("ssh-keygen", "-lf", "/etc/ssh/ssh_host_rsa_key.pub");
        String sha256Fingerprint = keyRes.getStdout().trim().split("\\s+")[1];

        SftpConnectorService sftp = new SftpConnectorService(
                SFTP.getHost(), SFTP.getMappedPort(22), "finops", "", "finopspass", sha256Fingerprint);
        assertThat(sftp.listFiles("upload")).contains("prices.csv");
        byte[] downloaded = sftp.downloadFile("upload/prices.csv");
        assertThat(new String(downloaded, StandardCharsets.UTF_8)).contains("US0378331005");
    }
}
