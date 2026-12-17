package com.finops.platform.execution;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionOrderRepository extends JpaRepository<ExecutionOrder, String> {

    boolean existsByClientOrderId(String clientOrderId);

    Optional<ExecutionOrder> findByClientOrderId(String clientOrderId);

    List<ExecutionOrder> findByStateIn(List<OrderState> states);

    List<ExecutionOrder> findByAccountIdAndStateIn(String accountId, List<OrderState> states);
}
