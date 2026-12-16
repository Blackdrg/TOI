package com.finops.platform.ledger;

import com.finops.platform.common.DecimalRules;
import com.finops.platform.common.MissingDataException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Converts monetary amounts between currencies using persisted FX rates; fails fast if rate is missing.
 */
@Service
public class FxConversionService {

    private final FxRateRepository fxRateRepository;

    public FxConversionService(FxRateRepository fxRateRepository) {
        this.fxRateRepository = fxRateRepository;
    }

    @Transactional(readOnly = true)
    public BigDecimal convert(BigDecimal amount, String fromCurrency, String toCurrency, LocalDate asOfDate, int targetScale) {
        DecimalRules.requirePresent(amount, "amount");
        DecimalRules.requirePresent(fromCurrency, "fromCurrency");
        DecimalRules.requirePresent(toCurrency, "toCurrency");
        DecimalRules.requirePresent(asOfDate, "asOfDate");

        if (fromCurrency.equalsIgnoreCase(toCurrency)) {
            return DecimalRules.scaleMoney(amount, targetScale, RoundingMode.HALF_EVEN, "convertedAmount");
        }
        FxRate fx = fxRateRepository
                .findTopByBaseCurrencyAndQuoteCurrencyAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
                        fromCurrency, toCurrency, asOfDate)
                .orElseThrow(() -> new MissingDataException(
                        "Missing FX rate for " + fromCurrency + "/" + toCurrency + " on or before " + asOfDate));

        BigDecimal converted = amount.multiply(fx.getRate(), DecimalRules.CALC_CONTEXT);
        return DecimalRules.scaleMoney(converted, targetScale, RoundingMode.HALF_EVEN, "convertedAmount");
    }
}
