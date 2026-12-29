package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Column;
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
import java.util.List;

/**
 * 通知主表
 * <p>
 * 状态：0=草稿、1=已发布、2=已撤回、3=未发布（定时等待）、4=已过期
 *
 * @author panda
 */
@EqualsAndHashCode(callSuper = true)
@Schema(description = "系统通知")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_notification")
public class SystemNotification extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通知标题")
    private String title;

    @Schema(description = "公告栏目：notification_category 字典值")
    private String category;

    @Schema(description = "公告摘要；留空时由正文自动截取开头一段")
    private String summary;

    @Schema(description = "通知内容（支持纯文本/Markdown）")
    private String content;

    @Schema(description = "优先级：NORMAL/IMPORTANT/URGENT")
    private String priority;

    @Schema(description = "目标类型：ALL/ROLE/USER/RULES；RULES 表示按规则段组合")
    private String targetType;

    @Column(ignore = true)
    @Schema(description = "目标ID列表（旧模式使用）；targetType=ALL 时为空")
    private List<Long> targetIds;

    @Schema(description = "发布范围规则 JSON：[{mode,targetType,ids}]；targetType=RULES 时使用")
    private String targetRules;

    @Schema(description = "包含段中是否存在全体成员规则：1=是")
    private Integer targetIncludeAll;

    @Schema(description = "排除段中是否存在全体成员规则：1=是")
    private Integer targetExcludeAll;

    @Schema(description = "跳转链接（可选）")
    private String link;

    @Schema(description = "展示渠道：BOARD=公告栏，POPUP=登录弹窗，BANNER=顶部横幅，PINNED=置顶；逗号分隔")
    private String deliverChannels;

    @Schema(description = "阅读要求：0=无要求，1=必读，2=必读并回执")
    private Integer readRequired;

    @Schema(description = "发布提醒渠道：INAPP=站内信，EMAIL=邮件，SMS=短信；逗号分隔，默认 INAPP")
    private String remindChannels;

    @Schema(description = "附件列表 JSON 数组：[{name,url,size}]")
    private String attachments;

    @Schema(description = "定时发布开始时间；为空表示立即发布，status=3 未发布时为必填")
    private LocalDateTime publishTime;

    @Schema(description = "过期时间；为空表示长期有效，到达后公告自动过期")
    private LocalDateTime publishEndTime;

    @Schema(description = "状态：0=草稿，1=已发布，2=已撤回，3=未发布（定时等待），4=已过期")
    private Integer status;
}
