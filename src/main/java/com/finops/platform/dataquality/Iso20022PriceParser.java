package com.finops.platform.dataquality;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Parses ISO 20022 security price / statement XML messages (e.g. semt/setr Document with Valtn/Pric elements)
 * with XXE protection enabled.
 */
@Component
public class Iso20022PriceParser implements MarketDataParser {

    @Override
    public FileFormat format() {
        return FileFormat.ISO20022;
    }

    @Override
    public List<ParsedPriceRecord> parse(byte[] rawBytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            Document doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(rawBytes));
            NodeList items = doc.getElementsByTagName("SctyPric");
            List<ParsedPriceRecord> records = new ArrayList<>(items.getLength());
            for (int i = 0; i < items.getLength(); i++) {
                Element el = (Element) items.item(i);
                String isin = textOrNull(el, "ISIN");
                String idType = isin != null ? "ISIN" : textOrNull(el, "IdTp");
                String identifier = isin != null ? isin : textOrNull(el, "Id");
                BigDecimal price = parseDecimalSafe(textOrNull(el, "Val"));
                String currency = attrOrText(el, "Val", "Ccy");
                Instant eventTime = parseInstantOrDateSafe(textOrNull(el, "DtTm"), textOrNull(el, "Dt"));
                records.add(new ParsedPriceRecord(identifier, idType, price, currency, eventTime, i + 1));
            }
            return records;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse ISO 20022 message: " + e.getMessage(), e);
        }
    }

    private static String textOrNull(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) {
            return null;
        }
        String text = list.item(0).getTextContent();
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static String attrOrText(Element parent, String tag, String attr) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() > 0 && list.item(0) instanceof Element el && el.hasAttribute(attr)) {
            String val = el.getAttribute(attr).trim();
            if (!val.isEmpty()) {
                return val;
            }
        }
        return textOrNull(parent, attr);
    }

    private static BigDecimal parseDecimalSafe(String val) {
        if (val == null) {
            return null;
        }
        try {
            return new BigDecimal(val);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Instant parseInstantOrDateSafe(String dtTm, String dt) {
        try {
            if (dtTm != null) {
                return Instant.parse(dtTm);
            }
            if (dt != null) {
                return LocalDate.parse(dt).atStartOfDay(ZoneOffset.UTC).toInstant();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
