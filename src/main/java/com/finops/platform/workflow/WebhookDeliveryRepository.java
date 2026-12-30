package com.finops.platform.workflow;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDeliveryEntity, String> {
    List<WebhookDeliveryEntity> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<WebhookDeliveryEntity> findByStatusInAndNextRetryAtLessThanEqual(List<String> statuses, Instant now);
}
