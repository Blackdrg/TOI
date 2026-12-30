package com.finops.platform.referencedata;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/news")
public class NewsController {

    private static final List<NewsItem> WIRE = List.of(
            new NewsItem("NW-101", "NVDA", "REUTERS", "NVIDIA expands data-center interconnect roadmap ahead of Q4", Instant.now().toString()),
            new NewsItem("NW-102", "AAPL", "BLOOMBERG", "Apple services margin reaches record high in institutional channel", Instant.now().toString()),
            new NewsItem("NW-103", "MSFT", "WSJ", "Microsoft cloud capex accelerates for enterprise AI workloads", Instant.now().toString()),
            new NewsItem("NW-104", "RELIANCE.NS", "ET", "Reliance Industries announces new green-energy capital allocation", Instant.now().toString())
    );

    @GetMapping
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<NewsItem> getNews(@RequestParam(required = false) String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return WIRE;
        }
        return WIRE.stream()
                .filter(n -> n.symbol().equalsIgnoreCase(symbol))
                .toList();
    }

    public record NewsItem(String id, String symbol, String source, String headline, String publishedAt) {}
}
