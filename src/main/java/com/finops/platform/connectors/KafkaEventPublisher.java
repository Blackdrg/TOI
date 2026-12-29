package com.finops.platform.connectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Ordered, replayable event stream publisher for Apache Kafka.
 * Disabled by default in local/test profiles unless finops.connectors.kafka.enabled=true.
 */
@Component
public class KafkaEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final boolean enabled;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaEventPublisher(
            @Value("${finops.connectors.kafka.enabled:false}") boolean enabled,
            @org.springframework.beans.factory.annotation.Autowired(required = false) KafkaTemplate<String, String> kafkaTemplate) {
        this.enabled = enabled;
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(String topic, String key, String payload) {
        if (!enabled || kafkaTemplate == null) {
            throw new IllegalStateException("Kafka connector is disabled or unconfigured; cannot confirm broker acknowledgement");
        }
        try {
            kafkaTemplate.send(topic, key, payload).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while awaiting Kafka broker acknowledgement", e);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka broker acknowledgement failed: " + e.getMessage(), e);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }
}
