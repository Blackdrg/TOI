package com.finops.platform.risk;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskLimitRepository extends JpaRepository<RiskLimit, String> {

    Optional<RiskLimit> findTopByAccountIdOrderByTimestampRecordedTimeDesc(String accountId);
}
