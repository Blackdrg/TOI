package com.finops.platform.reconciliation;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationExceptionRepository extends JpaRepository<ReconciliationException, String> {

    List<ReconciliationException> findByStatusOrderBySlaDeadlineAsc(ExceptionStatus status);

    List<ReconciliationException> findByTenantIdAndStatusOrderBySlaDeadlineAsc(String tenantId, ExceptionStatus status);

    List<ReconciliationException> findByStatusAndSlaDeadlineBefore(ExceptionStatus status, Instant cutoff);
}
