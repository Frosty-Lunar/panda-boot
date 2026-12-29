package com.panda.system.domain.vo.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 管理端 - 公告回执统计 VO
 * <p>
 * 应回执人数与通知可见性使用同一受众口径（ALL 直通 / 规则段包含与排除叠加），
 * 因此「已回执 / 应回执」不会因为统计口径与可见性口径不一致而出现大于 100% 的情况。
 *
 * @author panda
 */
@Schema(description = "管理端 - 公告回执统计 VO")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class NotificationReceiptStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通知ID")
    private Long notificationId;

    @Schema(description = "阅读要求：0=无要求，1=必读，2=必读并回执")
    private Integer readRequired;

    @Schema(description = "应回执人数（按当前受众规则计算的启用账号数）")
    private Long audienceCount;

    @Schema(description = "已回执人数")
    private Long receiptCount;
}
