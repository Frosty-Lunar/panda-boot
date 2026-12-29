package com.panda.system.domain.dto.notification;

import com.panda.common.entity.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 我的通知分页查询参数
 *
 * @author panda
 */
@Schema(description = "我的通知分页查询参数")
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PageMyNotificationDTO extends PageParam {

    @Schema(description = "优先级；IMPORTANT / NORMAL / URGENT")
    private String priority;

    @Schema(description = "已读状态；true=已读, false=未读, null=全部")
    private Boolean isRead;

    @Schema(description = "展示渠道筛选；BOARD/POPUP/BANNER/PINNED，null=全部")
    private String channel;
}
