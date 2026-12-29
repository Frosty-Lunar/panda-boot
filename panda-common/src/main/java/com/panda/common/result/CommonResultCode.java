package com.panda.common.result;

import lombok.Getter;

/**
 * 自定义返回对象枚举信息
 */
@Getter
public enum CommonResultCode {
    SUCCESS(0, "操作成功！"),
    BAD_REQUEST(400, "操作失败！"),
    UNAUTHORIZED(401, "登录状态未登录或已过期，请重新登陆！"),
    REPLACED_ANOTHER_LOGIN(401, "您的账号在其他地方登录！"),
    FORBIDDEN(403, "无权限访问！"),
    NOT_FOUND(404, "请求资源不存在！"),
    INTERNAL_SERVER_ERROR(500, "服务器错误！"),
    SERVICE_UNAVAILABLE(503, "服务不可用！"),
    USER_ROUTE_ERROR(600, "用户路由异常！");

    private final Integer code;
    private final String message;

    CommonResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
