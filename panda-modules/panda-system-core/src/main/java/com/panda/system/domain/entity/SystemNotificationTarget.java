package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 通知受众关系（规则段明细）。
 * <p>
 * 旧数据：target_type 为空串，目标语义由 system_notification.target_type（ALL/ROLE/USER）解释。
 * 规则数据：target_type=ROLE/USER，mode=INCLUDE/EXCLUDE，由 system_notification 的 RULES 规则解释。
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table("system_notification_target")
public class SystemNotificationTarget extends BaseEntity {
    private Long notificationId;

    private Long targetId;

    /** 规则目标类型：ROLE/USER；旧数据为空串 */
    private String targetType;

    /** 规则方式：INCLUDE/EXCLUDE */
    private String mode;
}
