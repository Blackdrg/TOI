package com.finops.platform.dataquality;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.connectors.ClickHouseTickStore;
import com.finops.platform.referencedata.CorporateAction;
import com.finops.platform.referencedata.CorporateActionRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates Phase 2 data cleaning:
 * 1) Keeps raw file bytes unchanged with SHA-256 hash.
 * 2) Parses CSV, fixed-width, XML, FIX, or SWIFT.
 * 3) Maps identifiers with effective dates.
 * 4) Validates completeness, duplicates, staleness, range, and MAD z-score outliers.
 * 5) Applies corporate action adjustments while preserving unadjusted history.
 * 6) Ranks sources and routes conflicts to the review queue.
 */
@Service
public class DataCleaningService {

    private final Duration maxStaleness;
    private static final Map<String, Integer> SOURCE_RANK = Map.of(
            "PRIMARY_EXCHANGE", 1,
            "BLOOMBERG", 2,
            "REUTERS", 3,
            "VENDOR_B", 4);

    private final RawIngestFileRepository rawFileRepository;
    private final MarketDataParserRegistry parserRegistry;
    private final InstrumentIdentifierRepository identifierRepository;
    private final CleanedPriceRepository cleanedPriceRepository;
    private final CorporateActionRepository corporateActionRepository;
    private final CorporateActionAdjuster adjuster;
    private final DataConflictRepository conflictRepository;
    private final AuditLogService auditLogService;
    private final ClickHouseTickStore tickStore;

    public DataCleaningService(
            RawIngestFileRepository rawFileRepository,
            MarketDataParserRegistry parserRegistry,
            InstrumentIdentifierRepository identifierRepository,
            CleanedPriceRepository cleanedPriceRepository,
            CorporateActionRepository corporateActionRepository,
            CorporateActionAdjuster adjuster,
            DataConflictRepository conflictRepository,
            AuditLogService auditLogService,
            ClickHouseTickStore tickStore,
            @Value("${finops.dataquality.max-staleness-hours:72}") long maxStalenessHours) {
        this.rawFileRepository = rawFileRepository;
        this.parserRegistry = parserRegistry;
        this.identifierRepository = identifierRepository;
        this.cleanedPriceRepository = cleanedPriceRepository;
        this.corporateActionRepository = corporateActionRepository;
        this.adjuster = adjuster;
        this.conflictRepository = conflictRepository;
        this.auditLogService = auditLogService;
        this.tickStore = tickStore;
        this.maxStaleness = Duration.ofHours(maxStalenessHours);
    }

    @Transactional
    public IngestResult ingestPriceFile(
            String sourceName,
            FileFormat format,
            String fileName,
            byte[] rawBytes,
            Instant referenceNow,
            String actor) {
        DecimalRules.requirePresent(sourceName, "sourceName");
        DecimalRules.requirePresent(format, "format");
        DecimalRules.requirePresent(fileName, "fileName");
        DecimalRules.requirePresent(rawBytes, "rawBytes");

        Instant now = referenceNow != null ? referenceNow : Instant.now();
        List<ParsedPriceRecord> parsed = parserRegistry.getParser(format).parse(rawBytes);

        String fileId = UUID.randomUUID().toString();
        String sha256 = sha256Bytes(rawBytes);
        rawFileRepository.save(new RawIngestFile(
                fileId, sourceName, format, fileName, sha256, rawBytes, parsed.size(),
                new BitemporalTimestamp(now, Instant.now())));

        auditLogService.record(actor, "RAW_FILE_INGESTED", "RAW_FILE", fileId, sha256, now);

        int validCount = 0;
        int flaggedCount = 0;
        int conflictCount = 0;
        List<CleanedPrice> savedPrices = new ArrayList<>();
        List<ClickHouseTickStore.TickRow> validTicks = new ArrayList<>();

        for (ParsedPriceRecord rec : parsed) {
            if (isIncomplete(rec)) {
                flaggedCount++;
                openConflict("PRICE", fileId + ":" + rec.lineNumber(), "record",
                        "[{\"source\":\"" + sourceName + "\",\"flag\":\"INCOMPLETE\"}]",
                        sourceName, "MISSING_FIELDS", now);
                conflictCount++;
                continue;
            }

            LocalDate asOfDate = rec.eventTime().atZone(ZoneOffset.UTC).toLocalDate();
            var mappedOpt = identifierRepository.findEffective(rec.idType(), rec.rawIdentifier(), asOfDate);
            if (mappedOpt.isEmpty()) {
                flaggedCount++;
                openConflict("PRICE", rec.idType() + ":" + rec.rawIdentifier(), "instrumentId",
                        "[{\"source\":\"" + sourceName + "\",\"flag\":\"UNMAPPED_IDENTIFIER\"}]",
                        sourceName, rec.rawIdentifier(), now);
                conflictCount++;
                continue;
            }
            String instrumentId = mappedOpt.get().getInstrumentId();

            QualityFlag flag = evaluateQuality(instrumentId, sourceName, rec, now);
            double zScore = computeZScore(instrumentId, rec.price());

            List<CorporateAction> actions = corporateActionRepository.findByInstrumentIdOrderByExDateAsc(instrumentId);
            BigDecimal unadjusted = DecimalRules.scalePrice(rec.price(), "unadjustedPrice");
            BigDecimal adjusted = adjuster.adjustPrice(unadjusted, asOfDate, actions);

            CleanedPrice saved = cleanedPriceRepository.save(new CleanedPrice(
                    UUID.randomUUID().toString(),
                    instrumentId,
                    sourceName,
                    unadjusted,
                    adjusted,
                    rec.currency(),
                    zScore,
                    flag,
                    new BitemporalTimestamp(rec.eventTime(), Instant.now())));
            savedPrices.add(saved);

            if (flag == QualityFlag.VALID) {
                validCount++;
                validTicks.add(new ClickHouseTickStore.TickRow(instrumentId, sourceName, unadjusted, rec.eventTime()));
                conflictCount += checkCrossSourceConflict(instrumentId, sourceName, unadjusted, rec.eventTime());
            } else {
                flaggedCount++;
                openConflict("PRICE", instrumentId, "price",
                        "[{\"source\":\"" + sourceName + "\",\"price\":" + unadjusted.toPlainString()
                                + ",\"flag\":\"" + flag.name() + "\",\"z\":" + zScore + "}]",
                        sourceName, unadjusted.toPlainString(), rec.eventTime());
                conflictCount++;
            }
        }

        if (!validTicks.isEmpty()) {
            tickStore.writeTicks(validTicks);
        }
        return new IngestResult(fileId, sha256, parsed.size(), validCount, flaggedCount, conflictCount, savedPrices);
    }

    @Transactional
    public DataConflict resolveConflict(String conflictId, String reviewer, String chosenSource, String chosenValue, String note) {
        DataConflict conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown conflict: " + conflictId));
        if (conflict.getStatus() != ConflictStatus.OPEN) {
            throw new IllegalStateException("Conflict already closed: " + conflict.getStatus());
        }
        conflict.resolve(reviewer, chosenSource, chosenValue, note);
        DataConflict saved = conflictRepository.save(conflict);
        auditLogService.record(reviewer, "DATA_CONFLICT_RESOLVED", "DATA_CONFLICT", conflictId,
                chosenSource + "=" + chosenValue, Instant.now());
        return saved;
    }

    @Transactional
    public InstrumentIdentifier applySymbolChange(
            String instrumentId,
            String idType,
            String oldValue,
            String newValue,
            LocalDate effectiveDate,
            String actor) {
        DecimalRules.requirePresent(instrumentId, "instrumentId");
        DecimalRules.requirePresent(idType, "idType");
        DecimalRules.requirePresent(oldValue, "oldValue");
        DecimalRules.requirePresent(newValue, "newValue");
        DecimalRules.requirePresent(effectiveDate, "effectiveDate");

        identifierRepository.findEffective(idType, oldValue, effectiveDate.minusDays(1))
                .ifPresent(existing -> {
                    existing.closeEffectiveTo(effectiveDate.minusDays(1));
                    identifierRepository.save(existing);
                });

        Instant now = Instant.now();
        InstrumentIdentifier next = identifierRepository.save(new InstrumentIdentifier(
                UUID.randomUUID().toString(),
                instrumentId,
                idType,
                newValue,
                effectiveDate,
                null,
                new BitemporalTimestamp(effectiveDate.atStartOfDay(ZoneOffset.UTC).toInstant(), now)));
        auditLogService.record(actor, "SYMBOL_CHANGE_APPLIED", "INSTRUMENT_IDENTIFIER",
                next.getMappingId(), oldValue + "->" + newValue + "@" + effectiveDate, now);
        return next;
    }

    private QualityFlag evaluateQuality(String instrumentId, String sourceName, ParsedPriceRecord rec, Instant now) {
        if (rec.price().compareTo(BigDecimal.ZERO) <= 0) {
            return QualityFlag.OUT_OF_RANGE;
        }
        if (Duration.between(rec.eventTime(), now).abs().compareTo(maxStaleness) > 0) {
            return QualityFlag.STALE;
        }
        if (cleanedPriceRepository.existsByInstrumentIdAndSourceAndTimestampEventTime(instrumentId, sourceName, rec.eventTime())) {
            return QualityFlag.DUPLICATE;
        }
        double z = computeZScore(instrumentId, rec.price());
        if (Math.abs(z) > MadOutlierDetector.DEFAULT_Z_THRESHOLD) {
            return QualityFlag.OUTLIER;
        }
        return QualityFlag.VALID;
    }

    private double computeZScore(String instrumentId, BigDecimal candidate) {
        List<Double> history = cleanedPriceRepository.findByInstrumentIdOrderByTimestampEventTimeAsc(instrumentId)
                .stream()
                .filter(p -> p.getQualityFlag() == QualityFlag.VALID)
                .map(p -> p.getUnadjustedPrice().doubleValue())
                .toList();
        return MadOutlierDetector.computeZScore(candidate.doubleValue(), history);
    }

    private int checkCrossSourceConflict(String instrumentId, String newSource, BigDecimal newPrice, Instant eventTime) {
        List<CleanedPrice> existing = cleanedPriceRepository.findByInstrumentIdOrderByTimestampEventTimeAsc(instrumentId)
                .stream()
                .filter(p -> p.getTimestamp().getEventTime().equals(eventTime)
                        && !p.getSource().equals(newSource)
                        && p.getQualityFlag() == QualityFlag.VALID)
                .toList();
        int created = 0;
        for (CleanedPrice other : existing) {
            if (other.getUnadjustedPrice().compareTo(newPrice) != 0) {
                String preferredSource = rank(newSource) <= rank(other.getSource()) ? newSource : other.getSource();
                String preferredVal = preferredSource.equals(newSource)
                        ? newPrice.toPlainString()
                        : other.getUnadjustedPrice().toPlainString();
                String candidates = "[{\"source\":\"" + other.getSource() + "\",\"price\":" + other.getUnadjustedPrice().toPlainString()
                        + "},{\"source\":\"" + newSource + "\",\"price\":" + newPrice.toPlainString() + "}]";
                openConflict("PRICE", instrumentId, "price", candidates, preferredSource, preferredVal, eventTime);
                created++;
            }
        }
        return created;
    }

    private static int rank(String source) {
        return SOURCE_RANK.getOrDefault(source, 99);
    }

    private void openConflict(
            String entityType, String entityId, String fieldName, String candidatesJson,
            String chosenSource, String chosenValue, Instant eventTime) {
        conflictRepository.save(new DataConflict(
                UUID.randomUUID().toString(),
                entityType,
                entityId,
                fieldName,
                candidatesJson,
                chosenSource,
                chosenValue,
                new BitemporalTimestamp(eventTime, Instant.now())));
    }

    private static String sha256Bytes(byte[] bytes) {
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes);
            return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static boolean isIncomplete(ParsedPriceRecord rec) {
        return rec.rawIdentifier() == null
                || rec.idType() == null
                || rec.price() == null
                || rec.currency() == null
                || rec.eventTime() == null;
    }

    public record IngestResult(
            String fileId,
            String sha256Hash,
            int totalRecords,
            int validCount,
            int flaggedCount,
            int conflictCount,
            List<CleanedPrice> prices) {
    }
}
