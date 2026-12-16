package com.finops.platform.referencedata;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorporateActionRepository extends JpaRepository<CorporateAction, String> {

    List<CorporateAction> findByInstrumentIdOrderByExDateAsc(String instrumentId);
}
