package com.panda.log.interfaces.capture;

import com.panda.log.interfaces.capture.ApiLogContext;
import com.panda.log.interfaces.capture.ApiLogAsyncWriter;
import com.panda.api.log.ApiLogEvent;
import com.panda.api.log.LogEvent;
import com.panda.api.log.LogEventPublisher;
import com.panda.api.log.LogPermissionRecorder;
import com.panda.api.log.ApiLog;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiLogAsyncWriterTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final LogEventPublisher publisher = mock(LogEventPublisher.class);
    private final ApiLogAsyncWriter writer = new ApiLogAsyncWriter(publisher,
            new DefaultListableBeanFactory().getBeanProvider(LogPermissionRecorder.class), objectMapper);

    @Test
    void recordsOnlySanitizedStructuredPayloadsAndExplicitlyEnabledHeaders() throws Exception {
        Method method = SampleController.class.getDeclaredMethod("auditedEndpoint");
        ApiLogContext context = baseContext(method);
        context.setApiLog(method.getAnnotation(ApiLog.class));
        context.setRequestUrl("https://admin.example.test/api/users?token=url-secret");
        context.setRequestHeaders("Authorization: Bearer request-secret\nCookie: session=request-cookie\nX-Trace-Id: trace-1");
        context.setResponseHeaders("Set-Cookie: session=response-cookie\nContent-Type: application/json");
        context.setRequestParameterMap(Map.of("password", new String[]{"parameter-password"},
                "filter", new String[]{"active"}, "privateCode", new String[]{"private-code"}));
        context.setRequestArgs(new Object[]{Map.of("profile", Map.of("accessToken", "body-access-token"),
                "privateCode", "body-private-code", "displayName", "Alice")});
        context.setResult(Map.of("data", Map.of("refreshToken", "response-refresh-token", "name", "Alice")));
        context.setException(new IllegalStateException("database password: unexpected-detail"));

        writer.writeAsync(context);

        ApiLogEvent log = publishedLog();
        assertEquals("https://admin.example.test/api/users", log.requestUrl());
        assertFalse(log.requestUrl().contains("url-secret"));
        assertEquals("请求处理失败", log.errorMessage());
        assertFalse(log.errorMessage().contains("unexpected-detail"));
        assertEquals("Authorization: ***\nCookie: ***\nX-Trace-Id: trace-1", log.requestHeaders());
        assertEquals("Set-Cookie: ***\nContent-Type: application/json", log.responseHeaders());
        assertSensitiveFieldsRedacted(log.requestParams(), "password", "privateCode");
        assertFalse(log.requestParams().contains("parameter-password"));
        assertFalse(log.requestParams().contains("private-code"));
        assertSensitiveFieldsRedacted(log.requestBody(), "privateCode", "accessToken");
        assertFalse(log.requestBody().contains("body-access-token"));
        assertSensitiveFieldsRedacted(log.responseBody(), "refreshToken");
        assertFalse(log.responseBody().contains("response-refresh-token"));
        assertThrows(NoSuchFieldException.class, () -> ApiLogEvent.class.getDeclaredField("exceptionDetail"));
    }

    @Test
    void durationAndResponseStatusComeFromTheContextCapturedByAspectAndFilter() throws Exception {
        ApiLogContext context = baseContext(defaultMethod());
        context.setDurationMs(1234L);
        context.setResponseStatus(400);
        writer.writeAsync(context);
        ApiLogEvent log = publishedLog();
        assertEquals(1234L, log.duration());
        assertEquals(400, log.responseStatus());
    }

    @Test
    void oversizedPayloadsAreTruncatedBeforePublication() throws Exception {
        ApiLogContext context = baseContext(defaultMethod());
        context.setResult(Map.of("data", "x".repeat(20_000)));
        writer.writeAsync(context);
        ApiLogEvent log = publishedLog();
        assertTrue(log.responseBody().length() < 20_000);
        assertTrue(log.responseBody().contains("截断"));
    }

    @Test
    void doesNotPersistHeadersUnlessTheAnnotationExplicitlyEnablesThem() throws Exception {
        ApiLogContext context = baseContext(defaultMethod());
        context.setRequestHeaders("Authorization: Bearer request-secret");
        context.setResponseHeaders("Set-Cookie: session=response-cookie");
        context.setRequestParameterMap(Map.of("token", new String[]{"parameter-token"}));
        writer.writeAsync(context);
        ApiLogEvent log = publishedLog();
        assertNull(log.requestHeaders());
        assertNull(log.responseHeaders());
        assertFalse(log.requestParams().contains("parameter-token"));
    }

    @Test
    void freezesPayloadBeforePublishingAndDoesNotRetainRequestObjects() throws Exception {
        var result = new LinkedHashMap<String, Object>();
        result.put("name", "before");
        ApiLogContext context = baseContext(defaultMethod());
        context.setUsername("captured-user");
        context.setResult(result);
        writer.writeAsync(context);
        result.put("name", "after");
        context.setUsername("changed-user");
        ApiLogEvent log = publishedLog();
        assertEquals("captured-user", log.username());
        assertEquals("before", objectMapper.readTree(log.responseBody()).get("name").asString());
        assertTrue(ApiLogEvent.class.isRecord());
        for (var component : ApiLogEvent.class.getRecordComponents()) {
            Class<?> type = component.getType();
            assertTrue(type == String.class || type == Long.class || type == Integer.class
                    || type == LocalDateTime.class, component::getName);
        }
    }

    @Test
    void publicationFailureDoesNotChangeRequestOutcome() throws Exception {
        doThrow(new IllegalStateException("storage password must not escape"))
                .when(publisher).publish(any());
        ApiLogContext context = baseContext(defaultMethod());
        assertDoesNotThrow(() -> writer.writeAsync(context));
        verify(publisher).publish(any(ApiLogEvent.class));
    }

    @Test
    void permissionAuditBridgeForwardsIdentityWithoutLoginDomain() throws Exception {
        LogPermissionRecorder permissions = mock(LogPermissionRecorder.class);
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("permissions", permissions);
        ApiLogAsyncWriter permissionWriter = new ApiLogAsyncWriter(publisher,
                beans.getBeanProvider(LogPermissionRecorder.class), objectMapper);
        var denied = mock(cn.dev33.satoken.exception.NotPermissionException.class);
        when(denied.getPermission()).thenReturn("system:user:read");
        ApiLogContext context = baseContext(defaultMethod());
        context.setPermissionException(denied);
        context.setUserId("7");
        context.setUsername("operator");
        context.setRealName("Operator");
        context.setRequestUri("/system/users");
        context.setClientIp("127.0.0.1");
        context.setUserAgent("agent");

        permissionWriter.writeAsync(context);

        verify(permissions).denied("7", "operator", "Operator", "system:user:read",
                "/system/users", "POST", "127.0.0.1", "agent");
    }

    @Test
    void dropsMalformedPayloadRatherThanPublishingItUnredacted() {
        String sanitized = ReflectionTestUtils.invokeMethod(writer, "desensitize", "not-json password=secret", null);
        assertNull(sanitized);
        verifyNoInteractions(publisher);
    }

    private Method defaultMethod() throws NoSuchMethodException {
        return SampleController.class.getDeclaredMethod("defaultEndpoint");
    }

    private ApiLogContext baseContext(Method method) {
        ApiLogContext context = new ApiLogContext();
        context.setMethod(method);
        context.setStartTime(LocalDateTime.of(2026, 8, 2, 12, 0));
        context.setEndTime(LocalDateTime.of(2026, 8, 2, 12, 0, 1));
        context.setRequestMethod("POST");
        context.setRequestUrl("https://admin.example.test/api/users");
        context.setSuccess(false);
        return context;
    }

    private ApiLogEvent publishedLog() {
        ArgumentCaptor<LogEvent> captor = ArgumentCaptor.forClass(LogEvent.class);
        verify(publisher).publish(captor.capture());
        return assertInstanceOf(ApiLogEvent.class, captor.getValue());
    }

    private void assertSensitiveFieldsRedacted(String json, String... names) {
        JsonNode root = objectMapper.readTree(json);
        for (String name : names) {
            assertTrue(containsRedactedField(root, name), () -> "Expected redacted field: " + name);
        }
    }

    private boolean containsRedactedField(JsonNode node, String name) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> property : node.properties()) {
                if (property.getKey().equalsIgnoreCase(name) && "***".equals(property.getValue().asString())) {
                    return true;
                }
                if (containsRedactedField(property.getValue(), name)) {
                    return true;
                }
            }
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                if (containsRedactedField(child, name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final class SampleController {
        @ApiLog(recordRequestHeaders = true, recordResponseHeaders = true, sensitiveFields = {"privateCode"})
        private void auditedEndpoint() {
        }

        private void defaultEndpoint() {
        }
    }
}
