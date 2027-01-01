package com.panda.system.domain.vo.monitor.onlineuser;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Sa-Token 会话采样范围内的有效后台登录统计，非网络连接统计")
public class OnlineUserStatsVO {
    private Long onlineUserCount;
    private Long onlineTerminalCount;
    private LocalDateTime sampledAt;
}
