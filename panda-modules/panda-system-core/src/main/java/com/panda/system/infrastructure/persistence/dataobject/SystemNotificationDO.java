package com.panda.system.infrastructure.persistence.dataobject;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Table;
import com.panda.framework.entity.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统通知表数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_notification")
public class SystemNotificationDO extends BaseDO {

    private String title;

    private String category;

    private String summary;

    private String content;

    private String priority;

    private String targetType;

    @Column(ignore = true)
    private List<Long> targetIds;

    private String targetRules;

    private Integer targetIncludeAll;

    private Integer targetExcludeAll;

    private String link;

    private String deliverChannels;

    private Integer readRequired;

    private String remindChannels;

    private String attachments;

    private LocalDateTime publishTime;

    private LocalDateTime publishEndTime;

    private Integer status;
}
