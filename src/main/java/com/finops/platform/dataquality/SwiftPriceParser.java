package com.finops.platform.dataquality;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Parses SWIFT MT535/MT564-style price blocks containing :35B:ISIN ..., :90B::MRKT//ACTU/CCY123,45, and :98A::STAT//YYYYMMDD.
 */
@Component
public class SwiftPriceParser implements MarketDataParser {

    private static final Pattern SEC_35B = Pattern.compile(":35B:(ISIN|CUSIP|SEDOL)\\s+([A-Z0-9]+)");
    private static final Pattern PX_90B = Pattern.compile(":90B::[A-Z]+//[A-Z]+/([A-Z]{3})([0-9,]+)");
    private static final Pattern DATE_98A = Pattern.compile(":98A::[A-Z]+//(\\d{8})");
    private static final DateTimeFormatter SWIFT_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    @Override
    public FileFormat format() {
        return FileFormat.SWIFT;
    }

    @Override
    public List<ParsedPriceRecord> parse(byte[] rawBytes) {
        String content = new String(rawBytes, StandardCharsets.UTF_8);
        String[] blocks = content.split("-\\}");
        List<ParsedPriceRecord> records = new ArrayList<>();
        int idx = 0;
        for (String block : blocks) {
            if (block.isBlank()) {
                continue;
            }
            idx++;
            Matcher sec = SEC_35B.matcher(block);
            Matcher px = PX_90B.matcher(block);
            Matcher dt = DATE_98A.matcher(block);

            String idType = sec.find() ? sec.group(1) : null;
            String identifier = idType != null ? sec.group(2) : null;

            String currency = px.find() ? px.group(1) : null;
            BigDecimal price = currency != null ? new BigDecimal(px.group(2).replace(',', '.')) : null;

            Instant eventTime = dt.find()
                    ? LocalDate.parse(dt.group(1), SWIFT_DATE).atStartOfDay(ZoneOffset.UTC).toInstant()
                    : null;

            if (identifier != null || price != null) {
                records.add(new ParsedPriceRecord(identifier, idType, price, currency, eventTime, idx));
            }
        }
        return records;
    }
}
