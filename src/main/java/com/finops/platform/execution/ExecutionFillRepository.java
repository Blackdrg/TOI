package com.finops.platform.execution;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionFillRepository extends JpaRepository<ExecutionFill, String> {

    List<ExecutionFill> findByOrderIdOrderByTimestampEventTimeAsc(String orderId);
}
