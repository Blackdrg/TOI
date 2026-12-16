package com.finops.platform.surveillance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SurveillanceOrderEventRepository extends JpaRepository<SurveillanceOrderEvent, Long> {

    List<SurveillanceOrderEvent> findByProcessedFalseOrderByTimestampEventTimeAsc();
}
