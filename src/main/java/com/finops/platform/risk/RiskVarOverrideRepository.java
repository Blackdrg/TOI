package com.finops.platform.risk;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskVarOverrideRepository extends JpaRepository<RiskVarOverride, String> {

    Optional<RiskVarOverride> findTopByAccountIdAndExpiresAtAfterOrderByTimestampRecordedTimeDesc(
            String accountId, Instant now);
}
