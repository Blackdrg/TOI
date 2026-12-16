package com.finops.platform.connectors;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {

    List<OutboxEvent> findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(String status, Instant asOf);

    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(String status);
}
