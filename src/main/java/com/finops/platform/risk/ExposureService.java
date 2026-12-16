package com.finops.platform.risk;

import com.finops.platform.common.DecimalRules;
import com.finops.platform.common.MissingDataException;
import com.finops.platform.ledger.LedgerReplayService;
import com.finops.platform.ledger.PositionView;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes account positions, PnL, gross/net exposure, single-name concentration, and limit breaches.
 */
@Service
public class ExposureService {

    private final LedgerReplayService ledgerReplayService;
    private final RiskLimitRepository limitRepository;

    public ExposureService(LedgerReplayService ledgerReplayService, RiskLimitRepository limitRepository) {
        this.ledgerReplayService = ledgerReplayService;
        this.limitRepository = limitRepository;
    }

    @Transactional(readOnly = true)
    public AccountRiskSnapshot evaluateAccount(
            String accountId, Instant asOf, Map<String, BigDecimal> markPricesByInstrument) {
        List<PositionView> positions = ledgerReplayService.replayAccountPositions(accountId, asOf, asOf);
        BigDecimal grossExposure = BigDecimal.ZERO;
        BigDecimal netExposure = BigDecimal.ZERO;
        BigDecimal totalPnl = BigDecimal.ZERO;
        BigDecimal maxSingleName = BigDecimal.ZERO;

        List<PositionExposure> details = new ArrayList<>();
        for (PositionView pos : positions) {
            BigDecimal markPrice = markPricesByInstrument.get(pos.instrumentId());
            if (markPrice == null) {
                throw new MissingDataException("Missing mark price for instrument: " + pos.instrumentId());
            }
            BigDecimal marketValue = pos.netQuantity().multiply(markPrice, DecimalRules.CALC_CONTEXT);
            BigDecimal absMarketValue = marketValue.abs();
            // Total PnL = current market value + cumulative net cash impact from trades
            BigDecimal pnl = marketValue.add(pos.netCashImpact(), DecimalRules.CALC_CONTEXT);

            grossExposure = grossExposure.add(absMarketValue, DecimalRules.CALC_CONTEXT);
            netExposure = netExposure.add(marketValue, DecimalRules.CALC_CONTEXT);
            totalPnl = totalPnl.add(pnl, DecimalRules.CALC_CONTEXT);
            if (absMarketValue.compareTo(maxSingleName) > 0) {
                maxSingleName = absMarketValue;
            }
            details.add(new PositionExposure(
                    pos.instrumentId(),
                    pos.netQuantity(),
                    markPrice,
                    DecimalRules.scaleMoney(marketValue, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "marketValue"),
                    DecimalRules.scaleMoney(pnl, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "pnl")));
        }

        double maxConcentrationPct = grossExposure.compareTo(BigDecimal.ZERO) == 0
                ? 0.0
                : maxSingleName.divide(grossExposure, DecimalRules.CALC_CONTEXT).doubleValue();

        List<String> breaches = new ArrayList<>();
        BigDecimal finalGross = grossExposure;
        limitRepository.findTopByAccountIdOrderByTimestampRecordedTimeDesc(accountId).ifPresent(limit -> {
            if (finalGross.compareTo(limit.getMaxGrossExposure()) > 0) {
                breaches.add("GROSS_EXPOSURE_LIMIT_BREACH: " + finalGross + " > " + limit.getMaxGrossExposure());
            }
            if (maxConcentrationPct > limit.getMaxSingleNamePct()) {
                breaches.add(String.format("CONCENTRATION_LIMIT_BREACH: %.4f > %.4f",
                        maxConcentrationPct, limit.getMaxSingleNamePct()));
            }
        });

        return new AccountRiskSnapshot(
                accountId,
                DecimalRules.scaleMoney(grossExposure, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "grossExposure"),
                DecimalRules.scaleMoney(netExposure, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "netExposure"),
                DecimalRules.scaleMoney(totalPnl, DecimalRules.DEFAULT_MONEY_SCALE, DecimalRules.DEFAULT_ROUNDING, "totalPnl"),
                maxConcentrationPct,
                details,
                breaches);
    }

    public record PositionExposure(
            String instrumentId,
            BigDecimal netQuantity,
            BigDecimal markPrice,
            BigDecimal marketValue,
            BigDecimal pnl) {
    }

    public record AccountRiskSnapshot(
            String accountId,
            BigDecimal grossExposure,
            BigDecimal netExposure,
            BigDecimal totalPnl,
            double maxConcentrationPct,
            List<PositionExposure> positions,
            List<String> limitBreaches) {
    }
}
