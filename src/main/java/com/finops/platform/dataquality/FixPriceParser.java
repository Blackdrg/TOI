package com.finops.platform.dataquality;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Parses FIX tag=value market data snapshots (SOH \u0001 or '|' delimited).
 * Uses standard FIX tags: 48=SecurityID, 22=SecurityIDSource (4=ISIN, 1=CUSIP, 2=SEDOL, 8=EXCHANGE_SYMBOL),
 * 55=Symbol, 270=MDEntryPx, 15=Currency, 52=SendingTime.
 */
@Component
public class FixPriceParser implements MarketDataParser {

    private static final DateTimeFormatter FIX_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HH:mm:ss[.SSS]");

    @Override
    public FileFormat format() {
        return FileFormat.FIX;
    }

    @Override
    public List<ParsedPriceRecord> parse(byte[] rawBytes) {
        String content = new String(rawBytes, StandardCharsets.UTF_8);
        String[] lines = content.split("\\R");
        List<ParsedPriceRecord> records = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] fields = line.split("[\u0001|]");
            Map<String, String> tags = new HashMap<>();
            for (String field : fields) {
                int eq = field.indexOf('=');
                if (eq > 0 && eq < field.length() - 1) {
                    tags.put(field.substring(0, eq), field.substring(eq + 1));
                }
            }
            String identifier = tags.getOrDefault("48", tags.get("55"));
            String idType = mapSecurityIdSource(tags.get("22"), tags.containsKey("48"));
            String pxStr = tags.get("270");
            String currency = tags.get("15");
            String sendingTime = tags.get("52");

            BigDecimal price = parseDecimalSafe(pxStr);
            Instant eventTime = parseFixTimeSafe(sendingTime);
            records.add(new ParsedPriceRecord(identifier, idType, price, currency, eventTime, i + 1));
        }
        return records;
    }

    private static BigDecimal parseDecimalSafe(String s) {
        if (s == null) return null;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return null; }
    }

    private static Instant parseFixTimeSafe(String s) {
        if (s == null) return null;
        try { return LocalDateTime.parse(s, FIX_TS).toInstant(ZoneOffset.UTC); } catch (Exception e) { return null; }
    }

    private static String mapSecurityIdSource(String tag22, boolean hasTag48) {
        if (!hasTag48) {
            return "EXCHANGE_SYMBOL";
        }
        if ("4".equals(tag22)) {
            return "ISIN";
        }
        if ("1".equals(tag22)) {
            return "CUSIP";
        }
        if ("2".equals(tag22)) {
            return "SEDOL";
        }
        return "EXCHANGE_SYMBOL";
    }
}
