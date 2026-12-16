package com.finops.platform.dataquality;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Parses fixed-width market data lines:
 * [0..16): idType, [16..32): identifier, [32..48): price, [48..51): currency, [51..75): eventTime (ISO-8601)
 */
@Component
public class FixedWidthPriceParser implements MarketDataParser {

    @Override
    public FileFormat format() {
        return FileFormat.FIXED_WIDTH;
    }

    @Override
    public List<ParsedPriceRecord> parse(byte[] rawBytes) {
        String content = new String(rawBytes, StandardCharsets.UTF_8);
        String[] lines = content.split("\\R");
        List<ParsedPriceRecord> records = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.isBlank()) {
                continue;
            }
            String idType = slice(line, 0, 16);
            String identifier = slice(line, 16, 32);
            String priceStr = slice(line, 32, 48);
            String currency = slice(line, 48, 51);
            String timeStr = slice(line, 51, Math.min(line.length(), 80));

            BigDecimal price = parseDecimalSafe(priceStr);
            Instant eventTime = parseInstantSafe(timeStr);
            records.add(new ParsedPriceRecord(identifier, idType, price, currency, eventTime, i + 1));
        }
        return records;
    }

    private static BigDecimal parseDecimalSafe(String s) {
        if (s == null) return null;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return null; }
    }

    private static Instant parseInstantSafe(String s) {
        if (s == null) return null;
        try { return Instant.parse(s); } catch (Exception e) { return null; }
    }

    private static String slice(String line, int start, int end) {
        if (line.length() <= start) {
            return null;
        }
        String sub = line.substring(start, Math.min(end, line.length())).trim();
        return sub.isEmpty() ? null : sub;
    }
}
