package com.finops.platform.ledger;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CashMovementRepository extends JpaRepository<CashMovement, Long> {

    List<CashMovement> findByTradeIdOrderByMovementSeqAsc(String tradeId);
}
