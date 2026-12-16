package com.finops.platform.dataquality;

import java.util.List;

public interface MarketDataParser {

    FileFormat format();

    List<ParsedPriceRecord> parse(byte[] rawBytes);
}
