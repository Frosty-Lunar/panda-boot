package com.panda.framework.web.filter;

import com.panda.framework.web.filter.TraceIdFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TraceIdFilterTest {

    @Test
    void generatesTraceIdExposesItToMdcAndResponseHeaderAndClearsMdcAfterwards() throws Exception {
        TraceIdFilter filter = new TraceIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/system/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        List<String> seenInChain = new ArrayList<>();
        FilterChain chain = (req, res) -> seenInChain.add(MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY));

        filter.doFilter(request, response, chain);

        String traceId = seenInChain.getFirst();
        assertTrue(traceId.matches("[0-9a-f]{32}"), () -> "unexpected generated traceId: " + traceId);
        assertEquals(traceId, response.getHeader(TraceIdFilter.TRACE_ID_HEADER));
        assertNull(MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY), () -> "MDC must be cleared after the request");
    }

    @Test
    void reusesValidIncomingTraceId() throws Exception {
        TraceIdFilter filter = new TraceIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/system/users");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "incoming-trace-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        List<String> seenInChain = new ArrayList<>();
        FilterChain chain = (req, res) -> seenInChain.add(MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY));

        filter.doFilter(request, response, chain);

        assertEquals("incoming-trace-123", seenInChain.getFirst());
        assertEquals("incoming-trace-123", response.getHeader(TraceIdFilter.TRACE_ID_HEADER));
    }

    @Test
    void regeneratesTraceIdWhenIncomingValueIsMalformedOrTooLong() throws Exception {
        TraceIdFilter filter = new TraceIdFilter();
        MockHttpServletResponse response = new MockHttpServletResponse();
        List<String> seenInChain = new ArrayList<>();
        FilterChain chain = (req, res) -> seenInChain.add(MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY));

        MockHttpServletRequest malformed = new MockHttpServletRequest("GET", "/x");
        malformed.addHeader(TraceIdFilter.TRACE_ID_HEADER, "bad id with spaces");
        filter.doFilter(malformed, response, chain);

        MockHttpServletRequest tooLong = new MockHttpServletRequest("GET", "/x");
        tooLong.addHeader(TraceIdFilter.TRACE_ID_HEADER, "a".repeat(65));
        filter.doFilter(tooLong, response, chain);

        assertEquals(2, seenInChain.size());
        for (String traceId : seenInChain) {
            assertNotEquals("bad id with spaces", traceId);
            assertTrue(traceId.matches("[0-9a-f]{32}"), () -> "unexpected regenerated traceId: " + traceId);
        }
    }
}
