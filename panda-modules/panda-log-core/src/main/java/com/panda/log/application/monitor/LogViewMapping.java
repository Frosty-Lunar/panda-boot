package com.panda.log.application.monitor;

import com.panda.api.log.ApiLogEvent;
import com.panda.api.log.LoginLogEvent;
import com.panda.api.log.LoginLogVO;
import com.panda.log.application.monitor.vo.apilog.*;
import com.panda.log.application.monitor.vo.loginlog.*;

final class LogViewMapping {
    private LogViewMapping() { }

    static ApiLogVO toApiLogVO(ApiLogEvent source) {
        ApiLogVO value = new ApiLogVO();
        value.setId(source.id());
        value.setCreator(source.creator());
        value.setCreateTime(source.createTime());
        value.setUpdater(source.updater());
        value.setUpdateTime(source.updateTime());
        value.setTraceId(source.traceId());
        value.setUserId(source.userId());
        value.setUsername(source.username());
        value.setRealName(source.realName());
        value.setApiName(source.apiName());
        value.setApiDescription(source.apiDescription());
        value.setRequestMethod(source.requestMethod());
        value.setRequestUrl(source.requestUrl());
        value.setClientIp(source.clientIp());
        value.setBrowser(source.browser());
        value.setOs(source.os());
        value.setStartTime(source.startTime());
        value.setEndTime(source.endTime());
        value.setDuration(source.duration());
        value.setSuccess(source.success());
        value.setErrorMessage(source.errorMessage());
        value.setResponseStatus(source.responseStatus());
        return value;
    }

    static ApiLogDetailVO toApiLogDetailVO(ApiLogEvent source) {
        ApiLogDetailVO value = new ApiLogDetailVO();
        value.setId(source.id());
        value.setCreator(source.creator());
        value.setCreateTime(source.createTime());
        value.setUpdater(source.updater());
        value.setUpdateTime(source.updateTime());
        value.setRequestParams(source.requestParams());
        value.setRequestBody(source.requestBody());
        value.setRequestHeaders(source.requestHeaders());
        value.setResponseBody(source.responseBody());
        value.setResponseHeaders(source.responseHeaders());
        value.setUserAgent(source.userAgent());
        value.setTraceId(source.traceId());
        value.setUserId(source.userId());
        value.setUsername(source.username());
        value.setRealName(source.realName());
        value.setApiName(source.apiName());
        value.setApiDescription(source.apiDescription());
        value.setRequestMethod(source.requestMethod());
        value.setRequestUrl(source.requestUrl());
        value.setClientIp(source.clientIp());
        value.setBrowser(source.browser());
        value.setOs(source.os());
        value.setStartTime(source.startTime());
        value.setEndTime(source.endTime());
        value.setDuration(source.duration());
        value.setSuccess(source.success());
        value.setErrorMessage(source.errorMessage());
        value.setResponseStatus(source.responseStatus());
        return value;
    }

    static ApiLogExportVO toApiLogExportVO(ApiLogEvent source) {
        ApiLogExportVO value = new ApiLogExportVO();
        value.setTraceId(source.traceId());
        value.setUserId(source.userId() == null ? null : source.userId().toString());
        value.setUsername(source.username());
        value.setRealName(source.realName());
        value.setApiName(source.apiName());
        value.setApiDescription(source.apiDescription());
        value.setRequestMethod(source.requestMethod());
        value.setRequestUrl(source.requestUrl());
        value.setClientIp(source.clientIp());
        value.setBrowser(source.browser());
        value.setOs(source.os());
        value.setStartTime(source.startTime());
        value.setEndTime(source.endTime());
        value.setDuration(source.duration());
        value.setSuccess(source.success() == null ? null : source.success().toString());
        value.setErrorMessage(source.errorMessage());
        value.setResponseStatus(source.responseStatus());
        value.setCreateTime(source.createTime());
        return value;
    }

    static LoginLogVO toLoginLogVO(LoginLogEvent source) {
        LoginLogVO value = new LoginLogVO();
        value.setId(source.id());
        value.setCreator(source.creator());
        value.setCreateTime(source.createTime());
        value.setUpdater(source.updater());
        value.setUpdateTime(source.updateTime());
        value.setUserId(source.userId());
        value.setUsername(source.username());
        value.setRealName(source.realName());
        value.setLoginIp(source.loginIp());
        value.setLoginLocation(source.loginLocation());
        value.setBrowser(source.browser());
        value.setOs(source.os());
        value.setLoginType(source.loginType());
        value.setLoginStatus(source.loginStatus());
        value.setLoginMessage(source.loginMessage());
        value.setLoginTime(source.loginTime());
        value.setLogoutTime(source.logoutTime());
        value.setDuration(source.duration());
        return value;
    }

    static LoginLogExportVO toLoginLogExportVO(LoginLogEvent source) {
        LoginLogExportVO value = new LoginLogExportVO();
        value.setUsername(source.username());
        value.setRealName(source.realName());
        value.setLoginIp(source.loginIp());
        value.setLoginLocation(source.loginLocation());
        value.setBrowser(source.browser());
        value.setOs(source.os());
        value.setLoginType(source.loginType());
        value.setLoginStatus(source.loginStatus());
        value.setLoginMessage(source.loginMessage());
        value.setLoginTime(source.loginTime());
        value.setLogoutTime(source.logoutTime());
        value.setDuration(source.duration());
        return value;
    }
}
