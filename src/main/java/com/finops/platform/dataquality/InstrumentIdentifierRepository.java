package com.finops.platform.dataquality;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InstrumentIdentifierRepository extends JpaRepository<InstrumentIdentifier, String> {

    @Query("""
            SELECT i FROM InstrumentIdentifier i
            WHERE i.idType = :idType
              AND i.idValue = :idValue
              AND i.effectiveFrom <= :asOfDate
              AND (i.effectiveTo IS NULL OR i.effectiveTo >= :asOfDate)
            """)
    Optional<InstrumentIdentifier> findEffective(
            @Param("idType") String idType,
            @Param("idValue") String idValue,
            @Param("asOfDate") LocalDate asOfDate);
}
