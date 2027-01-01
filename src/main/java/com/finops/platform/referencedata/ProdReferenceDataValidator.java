package com.finops.platform.referencedata;

import jakarta.annotation.PostConstruct;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fails fast in the 'prod' profile if any market penalty/financing rate is still marked UNVERIFIED
 * or if 2027 IN_EQUITY holiday calendars remain unpublished/unverified.
 */
@Component
@Profile("prod")
public class ProdReferenceDataValidator {

    private static final List<String> PENALTY_MARKETS = List.of("US_EQUITY", "IN_EQUITY", "UK_EQUITY", "EU_EQUITY");
    private final Environment environment;

    public ProdReferenceDataValidator(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void validateProductionReferenceData() {
        for (String market : PENALTY_MARKETS) {
            String source = environment.getProperty("finops.reconciliation.penalties.markets." + market + ".source");
            if (source != null && source.toUpperCase().contains("UNVERIFIED")) {
                throw new IllegalStateException(
                        "Production startup blocked: market penalty/financing rate for " + market
                                + " is marked UNVERIFIED (" + source + ")");
            }
        }
        String verifiedYears = environment.getProperty("finops.reference.holidays.IN_EQUITY.verified-years");
        if (verifiedYears != null && !verifiedYears.contains("2027")) {
            throw new IllegalStateException(
                    "Production startup blocked: IN_EQUITY 2027 holiday calendar is not verified");
        }
    }
}
