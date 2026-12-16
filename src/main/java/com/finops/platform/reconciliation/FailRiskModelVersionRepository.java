package com.finops.platform.reconciliation;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailRiskModelVersionRepository extends JpaRepository<FailRiskModelVersion, String> {

    Optional<FailRiskModelVersion> findTopByActiveTrueOrderByVersionNumberDesc();

    Optional<FailRiskModelVersion> findTopByOrderByVersionNumberDesc();
}
