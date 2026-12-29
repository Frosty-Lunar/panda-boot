package com.panda.common.handler;

import com.panda.common.handler.GlobalExceptionHandler;
import cn.dev33.satoken.exception.NotLoginException;
import com.panda.common.exception.BusinessException;
import com.panda.common.result.CommonResult;
import com.panda.common.result.CommonResultCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    @Test
    void mapsBusinessExceptionToHttp400InsteadOfAnHttp200FailureEnvelope() {
        ResponseEntity<CommonResult<Object>> response = exceptionHandler.handleBizException(
                new BusinessException("用户名已存在"));

        assertResponse(response, HttpStatus.BAD_REQUEST, CommonResultCode.BAD_REQUEST, "用户名已存在");
    }

    @Test
    void preservesAuthenticationVersionRejectionAsHttp401() {
        ResponseEntity<CommonResult<Object>> response = exceptionHandler.handleBizException(
                new BusinessException(401, "登录状态已失效，请重新登录"));
        assertResponse(response, HttpStatus.UNAUTHORIZED, CommonResultCode.UNAUTHORIZED,
                "登录状态已失效，请重新登录");
    }

    @Test
    void mapsCustomSessionRejectionTo401EvenWithoutAKnownLibraryErrorCode() {
        var rejection = new NotLoginException("Session revoked", "system", NotLoginException.INVALID_TOKEN);
        assertResponse(exceptionHandler.handleNotLoginException(rejection), HttpStatus.UNAUTHORIZED,
                CommonResultCode.UNAUTHORIZED, CommonResultCode.UNAUTHORIZED.getMessage());
    }

    @Test
    void mapsUnexpectedExceptionToHttp500() {
        ResponseEntity<CommonResult<Object>> response = exceptionHandler.handleException(
                new IllegalStateException("unexpected"));

        assertResponse(response, HttpStatus.INTERNAL_SERVER_ERROR, CommonResultCode.INTERNAL_SERVER_ERROR,
                CommonResultCode.INTERNAL_SERVER_ERROR.getMessage());
    }

    @Test
    void genericHandlerPreservesHttp404ForFrameworkResourceException() {
        ResponseEntity<CommonResult<Object>> response = exceptionHandler.handleException(
                new NoResourceFoundException(HttpMethod.GET, "/druid/", "druid/"));

        assertResponse(response, HttpStatus.NOT_FOUND, CommonResultCode.NOT_FOUND,
                CommonResultCode.NOT_FOUND.getMessage());
    }

    @Test
    void mapsMissingStaticResourceToHttp404InsteadOfInternalServerError() {
        ResponseEntity<CommonResult<Object>> response = exceptionHandler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/druid/", "druid/"));

        assertResponse(response, HttpStatus.NOT_FOUND, CommonResultCode.NOT_FOUND,
                CommonResultCode.NOT_FOUND.getMessage());
    }

    @Test
    void mapsMissingHandlerToHttp404InsteadOfInternalServerError() {
        ResponseEntity<CommonResult<Object>> response = exceptionHandler.handleNoHandlerFoundException(
                new NoHandlerFoundException("GET", "/unknown-endpoint", HttpHeaders.EMPTY));

        assertResponse(response, HttpStatus.NOT_FOUND, CommonResultCode.NOT_FOUND,
                CommonResultCode.NOT_FOUND.getMessage());
    }

    private static void assertResponse(ResponseEntity<CommonResult<Object>> response,
                                       HttpStatus status,
                                       CommonResultCode resultCode,
                                       String message) {
        assertEquals(status, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(resultCode.getCode(), response.getBody().getCode());
        assertEquals(message, response.getBody().getMessage());
    }
}
