package com.finops.platform.dataquality;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DataConflictRepository extends JpaRepository<DataConflict, String> {

    List<DataConflict> findByStatusOrderByTimestampRecordedTimeAsc(ConflictStatus status);
}
