package com.panda.system.domain.vo.notification;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.panda.system.domain.dto.notification.NotificationAttachmentDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台个人 - 通知项 VO
 * <p>
 * 映射前端 NotificationItem 契约，date 字段对应 createTime
 *
 * @author panda
 */
@Schema(description = "后台个人 - 通知项 VO")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class NotificationItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通知ID")
    private Long id;

    @Schema(description = "通知标题")
    private String title;

    @Schema(description = "通知内容")
    private String message;

    @Schema(description = "优先级：NORMAL/IMPORTANT/URGENT")
    private String priority;

    @Schema(description = "跳转链接")
    private String link;

    @Schema(description = "展示渠道：BOARD=公告栏，POPUP=登录弹窗，BANNER=顶部横幅，PINNED=置顶")
    private String deliverChannels;

    @Schema(description = "阅读要求：0=无要求，1=必读，2=必读并回执")
    private Integer readRequired;

    @JsonIgnore
    @Schema(hidden = true, description = "附件 JSON（数据库原始字段，不对外序列化）")
    private String attachments;

    @Schema(description = "附件列表")
    private List<NotificationAttachmentDTO> attachmentList;

    @Schema(description = "是否已读")
    private Boolean isRead;

    @Schema(description = "已读时间")
    private LocalDateTime readTime;

    @Schema(description = "回执确认时间；null=未回执（阅读要求=2 时有效）")
    private LocalDateTime receiptTime;

    @Schema(description = "创建时间（映射前端 date 字段）")
    private LocalDateTime date;
}
