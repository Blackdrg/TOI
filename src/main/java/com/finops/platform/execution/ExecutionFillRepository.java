package com.finops.platform.execution;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionFillRepository extends JpaRepository<ExecutionFill, String> {

    List<ExecutionFill> findByOrderIdOrderByTimestampEventTimeAsc(String orderId);

    Optional<ExecutionFill> findByVenueAndSessionIdAndTradeDateAndExecId(
            String venue, String sessionId, LocalDate tradeDate, String execId);
}
