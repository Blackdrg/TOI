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
            log.debug("Kafka connector disabled; skipping publish to topic={} key={}", topic, key);
            return;
        }
        kafkaTemplate.send(topic, key, payload);
    }

    public boolean isEnabled() {
        return enabled;
    }
}
