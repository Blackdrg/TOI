package com.finops.platform.connectors;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import quickfix.field.Side;

class ConnectorsTest {

    @Test
    void buildsValidFix44NewOrderSingleAndFormatsClickHouseTicks() {
        var gateway = new FixOrderGateway();
        var nos = gateway.buildNewOrderSingle("ORD-FIX-1", "AAPL", Side.BUY, 100.0, 195.25);
        assertThat(nos.toString()).contains("11=ORD-FIX-1").contains("55=AAPL");

        var tickStore = new ClickHouseTickStore(false, "http://localhost:8123");
        int count = tickStore.writeTicks(List.of(
                new ClickHouseTickStore.TickRow("INST-AAPL", "PRIMARY_EXCHANGE", new BigDecimal("195.25"), Instant.now())));
        assertThat(count).isZero();

        var kafka = new KafkaEventPublisher(false, null);
        assertThat(kafka.isEnabled()).isFalse();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> kafka.publish("finops.trades", "T1", "{}"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Kafka connector is disabled");
    }
}
