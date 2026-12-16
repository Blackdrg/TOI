package com.finops.platform.connectors;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Kafka consumer with retry & dead-letter queue (DLQ) routing for failed messages.
 */
@Component
public class KafkaEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventConsumer.class);

    private final KafkaEventPublisher publisher;
    private final AtomicInteger processedCount = new AtomicInteger(0);
    private final AtomicInteger deadLetteredCount = new AtomicInteger(0);

    public KafkaEventConsumer(KafkaEventPublisher publisher) {
        this.publisher = publisher;
    }

    @KafkaListener(
            topics = "${finops.connectors.kafka.inbound-topic:finops.inbound}",
            groupId = "${finops.connectors.kafka.group-id:finops-platform}",
            autoStartup = "${finops.connectors.kafka.enabled:false}")
    public void onMessage(String payload) {
        processWithDlq("finops.inbound", "key", payload, msg -> log.info("Consumed Kafka event: {}", msg));
    }

    public void processWithDlq(String topic, String key, String payload, Consumer<String> handler) {
        try {
            handler.accept(payload);
            processedCount.incrementAndGet();
        } catch (Exception ex) {
            log.warn("Kafka message processing failed on topic={}, routing to {}.dlq: {}", topic, topic, ex.getMessage());
            deadLetteredCount.incrementAndGet();
            publisher.publish(topic + ".dlq", key, payload);
        }
    }

    public int getProcessedCount() {
        return processedCount.get();
    }

    public int getDeadLetteredCount() {
        return deadLetteredCount.get();
    }
}
