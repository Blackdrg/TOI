package com.finops.platform.surveillance;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SurveillanceRuleVersionRepository extends JpaRepository<SurveillanceRuleVersion, String> {

    Optional<SurveillanceRuleVersion> findTopByRuleTypeAndStatusOrderByVersionNumberDesc(
            SurveillanceRuleType ruleType, RuleStatus status);
}
