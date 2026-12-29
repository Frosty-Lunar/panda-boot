package com.panda.system.domain.vo.notification;

import com.panda.common.entity.BaseVO;
import com.panda.system.domain.dto.notification.NotificationAttachmentDTO;
import com.panda.system.domain.dto.notification.NotificationTargetRuleDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理后台 - 通知详情 VO
 *
 * @author panda
 */
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 通知详情 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class FindSystemNotificationVO extends BaseVO {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通知标题")
    private String title;

    @Schema(description = "公告栏目")
    private String category;

    @Schema(description = "公告摘要")
    private String summary;

    @Schema(description = "通知内容")
    private String content;

    @Schema(description = "优先级")
    private String priority;

    @Schema(description = "目标类型：ALL/ROLE/USER/RULES")
    private String targetType;

    @Schema(description = "目标ID列表（解析后）")
    private List<Long> targetIds;

    @Schema(description = "发布范围规则段（解析后）")
    private List<NotificationTargetRuleDTO> targetRules;

    @Schema(description = "跳转链接")
    private String link;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "展示渠道：BOARD=公告栏，POPUP=登录弹窗，BANNER=顶部横幅，PINNED=置顶")
    private List<String> deliverChannels;

    @Schema(description = "阅读要求：0=无要求，1=必读，2=必读并回执")
    private Integer readRequired;

    @Schema(description = "发布提醒渠道：INAPP=站内信，EMAIL=邮件，SMS=短信；逗号分隔")
    private String remindChannels;

    @Schema(description = "附件列表（解析后）")
    private List<NotificationAttachmentDTO> attachments;

    @Schema(description = "定时发布开始时间；为空表示立即发布")
    private LocalDateTime publishTime;

    @Schema(description = "过期时间；为空表示长期有效")
    private LocalDateTime publishEndTime;
}
