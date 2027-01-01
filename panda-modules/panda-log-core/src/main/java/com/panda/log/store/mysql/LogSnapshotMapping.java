package com.panda.log.store.mysql;

import com.panda.api.log.ApiLogEvent;
import com.panda.api.log.LoginLogEvent;
import com.panda.log.store.mysql.dataobject.SystemApiLogDO;
import com.panda.log.store.mysql.dataobject.SystemLoginLogDO;

/** Explicit snapshot mapping between domain events and persistence data objects. */
final class LogSnapshotMapping {
    private LogSnapshotMapping() { }

    static ApiLogEvent snapshot(SystemApiLogDO value) {
        return new ApiLogEvent(
                value.getId(),
                value.getCreator(),
                value.getCreateTime(),
                value.getUpdater(),
                value.getUpdateTime(),
                value.getTraceId(),
                value.getUserId(),
                value.getUsername(),
                value.getRealName(),
                value.getApiName(),
                value.getApiDescription(),
                value.getRequestMethod(),
                value.getRequestUrl(),
                value.getRequestParams(),
                value.getRequestBody(),
                value.getRequestHeaders(),
                value.getResponseBody(),
                value.getResponseStatus(),
                value.getResponseHeaders(),
                value.getClientIp(),
                value.getUserAgent(),
                value.getBrowser(),
                value.getOs(),
                value.getStartTime(),
                value.getEndTime(),
                value.getDuration(),
                value.getSuccess(),
                value.getErrorMessage()
        );
    }

    static SystemApiLogDO entity(ApiLogEvent value) {
        return SystemApiLogDO.builder()
                .id(value.id())
                .creator(value.creator())
                .createTime(value.createTime())
                .updater(value.updater())
                .updateTime(value.updateTime())
                .traceId(value.traceId())
                .userId(value.userId())
                .username(value.username())
                .realName(value.realName())
                .apiName(value.apiName())
                .apiDescription(value.apiDescription())
                .requestMethod(value.requestMethod())
                .requestUrl(value.requestUrl())
                .requestParams(value.requestParams())
                .requestBody(value.requestBody())
                .requestHeaders(value.requestHeaders())
                .responseBody(value.responseBody())
                .responseStatus(value.responseStatus())
                .responseHeaders(value.responseHeaders())
                .clientIp(value.clientIp())
                .userAgent(value.userAgent())
                .browser(value.browser())
                .os(value.os())
                .startTime(value.startTime())
                .endTime(value.endTime())
                .duration(value.duration())
                .success(value.success())
                .errorMessage(value.errorMessage())
                .build();
    }

    static LoginLogEvent snapshot(SystemLoginLogDO value) {
        return new LoginLogEvent(
                value.getId(),
                value.getCreator(),
                value.getCreateTime(),
                value.getUpdater(),
                value.getUpdateTime(),
                value.getUserId(),
                value.getUsername(),
                value.getRealName(),
                value.getLoginIp(),
                value.getLoginLocation(),
                value.getBrowser(),
                value.getOs(),
                value.getUserAgent(),
                value.getLoginType(),
                value.getLoginStatus(),
                value.getLoginMessage(),
                value.getLogoutMessage(),
                value.getTokenFingerprint(),
                value.getLoginTime(),
                value.getLogoutTime(),
                value.getDuration()
        );
    }

    static SystemLoginLogDO entity(LoginLogEvent value) {
        return SystemLoginLogDO.builder()
                .id(value.id())
                .creator(value.creator())
                .createTime(value.createTime())
                .updater(value.updater())
                .updateTime(value.updateTime())
                .userId(value.userId())
                .username(value.username())
                .realName(value.realName())
                .loginIp(value.loginIp())
                .loginLocation(value.loginLocation())
                .browser(value.browser())
                .os(value.os())
                .userAgent(value.userAgent())
                .loginType(value.loginType())
                .loginStatus(value.loginStatus())
                .loginMessage(value.loginMessage())
                .logoutMessage(value.logoutMessage())
                .tokenFingerprint(value.tokenFingerprint())
                .loginTime(value.loginTime())
                .logoutTime(value.logoutTime())
                .duration(value.duration())
                .build();
    }
}
