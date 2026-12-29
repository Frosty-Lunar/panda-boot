package com.panda.log.application.login;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 登录日志事件载体
 * 在 Sa-Token Listener 回调（HTTP 线程）中采集上下文，传递给异步写入器
 *
 * @author Panda
 */
@Data
@AllArgsConstructor
public class LoginLogEvent {

    private Object loginId;
    private String username;
    private String realName;
    private String tokenValue;
    private EventType eventType;
    private String clientIp;
    private String userAgent;
    private LocalDateTime eventTime;
    private String message;

    /**
     * 认证事件类型
     */
    public enum EventType {
        /** 登录成功 */
        LOGIN,
        /** 主动注销 */
        LOGOUT,
        /** 被踢下线 */
        KICKOUT,
        /** 被顶下线 */
        REPLACED
    }
}