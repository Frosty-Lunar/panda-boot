package com.panda.log.interfaces.capture;

import com.panda.log.interfaces.capture.ApiLogCompletionFilter;
import com.panda.log.interfaces.capture.ApiLogContext;
import com.panda.log.interfaces.capture.ApiLogAsyncWriter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ApiLogCompletionFilterTest {

    @Test
    void completesContextWithResponseStatusAndHeadersThenTriggersWrite() throws Exception {
        ApiLogAsyncWriter writer = mock(ApiLogAsyncWriter.class);
        ApiLogCompletionFilter filter = new ApiLogCompletionFilter(writer);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/system/users");
        ApiLogContext context = new ApiLogContext();
        request.setAttribute(ApiLogContext.REQUEST_ATTRIBUTE, context);
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.addHeader("X-Trace-Id", "trace-1");
        FilterChain chain = (req, res) -> ((MockHttpServletResponse) res).setStatus(403);

        filter.doFilter(request, response, chain);

        ArgumentCaptor<ApiLogContext> captor = ArgumentCaptor.forClass(ApiLogContext.class);
        verify(writer).writeAsync(captor.capture());
        assertEquals(403, captor.getValue().getResponseStatus());
        assertEquals("X-Trace-Id: trace-1", captor.getValue().getResponseHeaders());
        assertNull(request.getAttribute(ApiLogContext.REQUEST_ATTRIBUTE));
    }

    @Test
    void rethrowsChainExceptionsAfterCompletingTheContext() throws Exception {
        ApiLogAsyncWriter writer = mock(ApiLogAsyncWriter.class);
        ApiLogCompletionFilter filter = new ApiLogCompletionFilter(writer);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/system/users");
        request.setAttribute(ApiLogContext.REQUEST_ATTRIBUTE, new ApiLogContext());
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(500);
        FilterChain chain = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        try {
            filter.doFilter(request, response, chain);
            org.junit.jupiter.api.Assertions.fail("expected exception to propagate");
        } catch (IllegalStateException expected) {
            // 全局异常处理器之前的异常必须继续向上传播
        }

        verify(writer).writeAsync(org.mockito.ArgumentMatchers.any(ApiLogContext.class));
    }

    @Test
    void ignoresRequestsWithoutApiLogContext() throws Exception {
        ApiLogAsyncWriter writer = mock(ApiLogAsyncWriter.class);
        ApiLogCompletionFilter filter = new ApiLogCompletionFilter(writer);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/static/app.js");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        verifyNoInteractions(writer);
    }
}
