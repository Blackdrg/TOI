package com.finops.platform.surveillance;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SurveillanceCaseRepository extends JpaRepository<SurveillanceCase, String> {

    List<SurveillanceCase> findByStatusOrderByTimestampRecordedTimeAsc(CaseStatus status);

    List<SurveillanceCase> findByTimestampEventTimeBetween(Instant from, Instant to);
}
