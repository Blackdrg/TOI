package com.finops.platform.dataquality;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class MarketDataParserRegistry {

    private final Map<FileFormat, MarketDataParser> parsers = new EnumMap<>(FileFormat.class);

    public MarketDataParserRegistry(List<MarketDataParser> parserList) {
        for (MarketDataParser parser : parserList) {
            parsers.put(parser.format(), parser);
        }
    }

    public MarketDataParser getParser(FileFormat format) {
        MarketDataParser parser = parsers.get(format);
        if (parser == null) {
            throw new IllegalArgumentException("No parser registered for format: " + format);
        }
        return parser;
    }
}
