package com.panda.system.domain.vo.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 后台个人 - 通知统计 VO
 * <p>
 * 返回当前账号的未读通知总数
 *
 * @author panda
 */
@Schema(description = "后台个人 - 通知统计 VO")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MyNotificationStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "未读通知总数")
    private long unreadCount;
}
