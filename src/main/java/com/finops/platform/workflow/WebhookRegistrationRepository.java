package com.finops.platform.workflow;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WebhookRegistrationRepository extends JpaRepository<WebhookRegistrationEntity, String> {
    List<WebhookRegistrationEntity> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<WebhookRegistrationEntity> findByTenantIdAndEventTypeAndActiveTrue(String tenantId, String eventType);
}
