package com.finops.platform.reconciliation;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.DecimalRules;
import com.finops.platform.ledger.Side;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 3-File Reconciliation Import & Batching Service (WP-06).
 *
 * <p>Ingests Internal Ledger, Custodian/Prime Broker, and Clearing/Bank CSV files simultaneously,
 * validates schemas, groups them into a batch, performs tolerance-based 3-way auto-matching
 * using strict {@link BigDecimal} arithmetic, and flags exceptions for breaks.
 */
@Service
public class ThreeFileReconciliationService {

    private static final List<String> REQUIRED_HEADERS =
            List.of("tradeRef", "accountId", "instrumentId", "side", "quantity", "price", "currency");

    private final AuditLogService auditLogService;

    public ThreeFileReconciliationService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    public ThreeFileBatchResult importAndReconcile(
            MultipartFile internalLedgerFile,
            MultipartFile custodianFile,
            MultipartFile clearingFile,
            BigDecimal qtyTolerance,
            BigDecimal priceTolerance,
            String actor) {
        BigDecimal effectiveQtyTol = qtyTolerance != null ? qtyTolerance : BigDecimal.ZERO;
        BigDecimal effectivePriceTol = priceTolerance != null ? priceTolerance : new BigDecimal("0.01");

        Map<String, ReconRow> internalRows = parseCsv(internalLedgerFile, "INTERNAL_LEDGER");
        Map<String, ReconRow> custodianRows = parseCsv(custodianFile, "CUSTODIAN");
        Map<String, ReconRow> clearingRows = parseCsv(clearingFile, "CLEARING");

        String batchId = "BATCH-" + UUID.randomUUID();
        Set<String> allRefs = new LinkedHashSet<>();
        allRefs.addAll(internalRows.keySet());
        allRefs.addAll(custodianRows.keySet());
        allRefs.addAll(clearingRows.keySet());

        int matchedCount = 0;
        List<ThreeFileBreak> breaks = new ArrayList<>();

        for (String ref : allRefs) {
            ReconRow internal = internalRows.get(ref);
            ReconRow custodian = custodianRows.get(ref);
            ReconRow clearing = clearingRows.get(ref);

            if (internal == null || custodian == null || clearing == null) {
                breaks.add(new ThreeFileBreak(
                        batchId,
                        ref,
                        "MISSING_LEG",
                        "Missing in: " + missingSources(internal, custodian, clearing),
                        internal != null ? internal.quantity() : null,
                        custodian != null ? custodian.quantity() : null,
                        clearing != null ? clearing.quantity() : null));
                continue;
            }

            boolean qtyMatch = withinTolerance(internal.quantity(), custodian.quantity(), effectiveQtyTol)
                    && withinTolerance(internal.quantity(), clearing.quantity(), effectiveQtyTol);
            boolean priceMatch = withinTolerance(internal.price(), custodian.price(), effectivePriceTol)
                    && withinTolerance(internal.price(), clearing.price(), effectivePriceTol);

            if (qtyMatch && priceMatch && internal.side() == custodian.side() && internal.side() == clearing.side()) {
                matchedCount++;
            } else {
                String reason = !qtyMatch ? "QUANTITY_MISMATCH" : (!priceMatch ? "PRICE_MISMATCH" : "SIDE_MISMATCH");
                breaks.add(new ThreeFileBreak(
                        batchId,
                        ref,
                        reason,
                        "Tolerance check failed across 3 sources",
                        internal.quantity(),
                        custodian.quantity(),
                        clearing.quantity()));
            }
        }

        auditLogService.record(
                actor,
                "THREE_FILE_RECON_BATCH",
                "RECON_BATCH",
                batchId,
                "total=" + allRefs.size() + "|matched=" + matchedCount + "|breaks=" + breaks.size(),
                Instant.now());

        return new ThreeFileBatchResult(
                batchId,
                allRefs.size(),
                matchedCount,
                breaks.size(),
                breaks);
    }

    private Map<String, ReconRow> parseCsv(MultipartFile file, String sourceName) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Missing or empty file for source: " + sourceName);
        }
        Map<String, ReconRow> rows = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new IllegalArgumentException("Empty CSV header for source: " + sourceName);
            }
            String[] headers = headerLine.split(",");
            Map<String, Integer> colIdx = new LinkedHashMap<>();
            for (int i = 0; i < headers.length; i++) {
                colIdx.put(headers[i].trim(), i);
            }
            for (String required : REQUIRED_HEADERS) {
                if (!colIdx.containsKey(required)) {
                    throw new IllegalArgumentException(
                            "Missing required column '" + required + "' in " + sourceName);
                }
            }

            String line;
            int lineNum = 1;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length < REQUIRED_HEADERS.size()) {
                    throw new IllegalArgumentException(
                            "Malformed row " + lineNum + " in " + sourceName);
                }
                String tradeRef = parts[colIdx.get("tradeRef")].trim();
                String accountId = parts[colIdx.get("accountId")].trim();
                String instrumentId = parts[colIdx.get("instrumentId")].trim();
                Side side = Side.valueOf(parts[colIdx.get("side")].trim().toUpperCase());
                BigDecimal qty = DecimalRules.scaleQuantity(
                        new BigDecimal(parts[colIdx.get("quantity")].trim()), "quantity");
                BigDecimal price = DecimalRules.scalePrice(
                        new BigDecimal(parts[colIdx.get("price")].trim()), "price");
                String currency = parts[colIdx.get("currency")].trim();

                rows.put(tradeRef, new ReconRow(tradeRef, accountId, instrumentId, side, qty, price, currency));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read CSV for " + sourceName, e);
        }
        return rows;
    }

    private boolean withinTolerance(BigDecimal a, BigDecimal b, BigDecimal tolerance) {
        return a.subtract(b).abs().compareTo(tolerance) <= 0;
    }

    private String missingSources(ReconRow internal, ReconRow custodian, ReconRow clearing) {
        List<String> missing = new ArrayList<>();
        if (internal == null) missing.add("INTERNAL_LEDGER");
        if (custodian == null) missing.add("CUSTODIAN");
        if (clearing == null) missing.add("CLEARING");
        return String.join(", ", missing);
    }

    public record ReconRow(
            String tradeRef,
            String accountId,
            String instrumentId,
            Side side,
            BigDecimal quantity,
            BigDecimal price,
            String currency) {}

    public record ThreeFileBreak(
            String batchId,
            String tradeRef,
            String breakType,
            String detail,
            BigDecimal internalQty,
            BigDecimal custodianQty,
            BigDecimal clearingQty) {}

    public record ThreeFileBatchResult(
            String batchId,
            int totalRecords,
            int matchedCount,
            int breakCount,
            List<ThreeFileBreak> breaks) {}
}
