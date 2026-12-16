package com.finops.platform.dataquality;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CleanedPriceRepository extends JpaRepository<CleanedPrice, String> {

    List<CleanedPrice> findByInstrumentIdOrderByTimestampEventTimeAsc(String instrumentId);

    boolean existsByInstrumentIdAndSourceAndTimestampEventTime(String instrumentId, String source, Instant eventTime);
}
