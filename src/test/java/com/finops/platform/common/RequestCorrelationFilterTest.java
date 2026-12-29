package com.finops.platform.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestCorrelationFilterTest {

    private final RequestCorrelationFilter filter = new RequestCorrelationFilter();

    @Test
    void generatesRequestIdWhenMissingAndCleansMdc() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/test");
        MockHttpServletResponse res = new MockHttpServletResponse();

        FilterChain chain = (request, response) -> {
            assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isNotBlank();
        };

        filter.doFilter(req, res, chain);

        String headerId = res.getHeader(RequestCorrelationFilter.HEADER_NAME);
        assertThat(headerId).isNotBlank();
        assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isNull();
    }

    @Test
    void propagatesIncomingRequestIdAndCleansMdc() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/test");
        req.addHeader(RequestCorrelationFilter.HEADER_NAME, "corr-12345");
        MockHttpServletResponse res = new MockHttpServletResponse();

        FilterChain chain = (request, response) -> {
            assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isEqualTo("corr-12345");
        };

        filter.doFilter(req, res, chain);

        assertThat(res.getHeader(RequestCorrelationFilter.HEADER_NAME)).isEqualTo("corr-12345");
        assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isNull();
    }
}
