package com.finops.platform.risk;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskSimulationRunRepository extends JpaRepository<RiskSimulationRun, String> {

    Optional<RiskSimulationRun> findTopByAccountIdOrderByTimestampRecordedTimeDesc(String accountId);
}
