package com.panda.system.domain.vo.monitor.onlineuser;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Schema(description = "有效后台登录会话；不代表浏览器或网络连接当前在线")
public class OnlineUserVO {
    private String sessionId;
    private Long userId;
    private String username;
    private String realName;
    private String deviceId;
    private String loginIp;
    private String loginLocation;
    private String browser;
    private String os;
    private LocalDateTime loginTime;
    private LocalDateTime lastSeenAt;
    private LocalDateTime expiresAt;
    private LocalDateTime refreshExpiresAt;
    private Long duration;
    private String durationFormatted;
}
