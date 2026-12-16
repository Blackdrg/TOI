package com.finops.platform.execution;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionOrderRepository extends JpaRepository<ExecutionOrder, String> {

    boolean existsByClientOrderId(String clientOrderId);

    List<ExecutionOrder> findByStateIn(List<OrderState> states);
}
