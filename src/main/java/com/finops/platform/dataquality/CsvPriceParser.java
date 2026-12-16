package com.finops.platform.dataquality;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Parses CSV market data with header: idType,identifier,price,currency,eventTime
 */
@Component
public class CsvPriceParser implements MarketDataParser {

    @Override
    public FileFormat format() {
        return FileFormat.CSV;
    }

    @Override
    public List<ParsedPriceRecord> parse(byte[] rawBytes) {
        String content = new String(rawBytes, StandardCharsets.UTF_8);
        String[] lines = content.split("\\R");
        List<ParsedPriceRecord> records = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("idtype,"))) {
                continue;
            }
            String[] cols = line.split(",", -1);
            String idType = cols.length > 0 && !cols[0].isBlank() ? cols[0].trim() : null;
            String identifier = cols.length > 1 && !cols[1].isBlank() ? cols[1].trim() : null;
            BigDecimal price = parseDecimalSafe(cols.length > 2 ? cols[2].trim() : null);
            String currency = cols.length > 3 && !cols[3].isBlank() ? cols[3].trim() : null;
            Instant eventTime = parseInstantSafe(cols.length > 4 ? cols[4].trim() : null);
            records.add(new ParsedPriceRecord(identifier, idType, price, currency, eventTime, i + 1));
        }
        return records;
    }

    private static BigDecimal parseDecimalSafe(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Instant parseInstantSafe(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Instant.parse(s);
        } catch (Exception e) {
            return null;
        }
    }
}
