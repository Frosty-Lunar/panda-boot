package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 通知-用户关联表（惰性展开）
 * <p>
 * 用户首次操作（标记已读/删除）时才 INSERT 一行
 *
 * @author panda
 */
@EqualsAndHashCode(callSuper = true)
@Schema(description = "用户通知状态")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_user_notification")
public class SystemUserNotification extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通知ID")
    private Long notificationId;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "已读时间；null=未读")
    private LocalDateTime readTime;

    @Schema(description = "回执确认时间；null=未回执（仅阅读要求=2 时使用）")
    private LocalDateTime receiptTime;

    @Schema(description = "删除时间（软删）；null=未删除")
    private LocalDateTime removedTime;
}
