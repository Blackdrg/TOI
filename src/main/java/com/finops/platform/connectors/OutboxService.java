package com.finops.platform.connectors;

import com.finops.platform.security.TenantAccessService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox service guaranteeing at-least-once event delivery with retries and dead-lettering.
 */
@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final KafkaEventPublisher kafkaPublisher;
    private final TenantAccessService tenantAccessService;
    private final int maxRetries;
    private final String schedulerActor;

    public OutboxService(
            OutboxEventRepository repository,
            KafkaEventPublisher kafkaPublisher,
            TenantAccessService tenantAccessService,
            @Value("${finops.connectors.outbox.max-retries:3}") int maxRetries,
            @Value("${finops.scheduler.actor:svc_scheduler}") String schedulerActor) {
        this.repository = repository;
        this.kafkaPublisher = kafkaPublisher;
        this.tenantAccessService = tenantAccessService;
        this.maxRetries = maxRetries;
        this.schedulerActor = schedulerActor;
    }

    @Transactional
    public OutboxEvent enqueue(String topic, String partitionKey, String payload) {
        return repository.save(new OutboxEvent(
                UUID.randomUUID().toString(), topic, partitionKey, payload, Instant.now()));
    }

    @Scheduled(fixedDelayString = "${finops.connectors.outbox.poll-ms:5000}")
    @Transactional
    public int dispatchPending() {
        return dispatchPending(schedulerActor);
    }

    @Transactional
    public int dispatchPending(String actor) {
        tenantAccessService.assertCanAccessAllTenants(actor);
        Instant now = Instant.now();
        List<OutboxEvent> pending = repository
                .findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc("PENDING", now);
        int published = 0;
        for (OutboxEvent event : pending) {
            try {
                kafkaPublisher.publish(event.getTopic(), event.getPartitionKey(), event.getPayload());
                event.markPublished();
                published++;
            } catch (Exception ex) {
                long backoffSeconds = 1L << Math.min(6, event.getRetryCount());
                event.recordFailure(ex.getMessage(), maxRetries, now.plusSeconds(backoffSeconds));
            }
            repository.save(event);
        }
        return published;
    }
}
