package com.finops.platform.dataquality;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Parses XML price feeds (<prices><tick><idType>...</idType><identifier>...</identifier><price>...</price><currency>...</currency><eventTime>...</eventTime></tick></prices>)
 * with XXE protection enabled.
 */
@Component
public class XmlPriceParser implements MarketDataParser {

    @Override
    public FileFormat format() {
        return FileFormat.XML;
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
            NodeList ticks = doc.getElementsByTagName("tick");
            List<ParsedPriceRecord> records = new ArrayList<>(ticks.getLength());
            for (int i = 0; i < ticks.getLength(); i++) {
                Element el = (Element) ticks.item(i);
                String idType = textOrNull(el, "idType");
                String identifier = textOrNull(el, "identifier");
                String priceStr = textOrNull(el, "price");
                String currency = textOrNull(el, "currency");
                String timeStr = textOrNull(el, "eventTime");
                records.add(new ParsedPriceRecord(
                        identifier,
                        idType,
                        priceStr != null ? new BigDecimal(priceStr) : null,
                        currency,
                        timeStr != null ? Instant.parse(timeStr) : null,
                        i + 1));
            }
            return records;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse XML price feed: " + e.getMessage(), e);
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
}
