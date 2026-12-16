package com.finops.platform.ledger;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FxRateRepository extends JpaRepository<FxRate, String> {

    Optional<FxRate> findTopByBaseCurrencyAndQuoteCurrencyAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
            String baseCurrency, String quoteCurrency, LocalDate effectiveDate);
}
