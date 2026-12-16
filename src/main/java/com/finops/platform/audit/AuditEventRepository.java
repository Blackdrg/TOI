package com.finops.platform.audit;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    Optional<AuditEvent> findTopByOrderBySeqNoDesc();

    List<AuditEvent> findAllByOrderBySeqNoAsc();
}
