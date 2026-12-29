package com.panda.system.domain.dto.notification;

import com.panda.common.constant.CommonConstant;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 管理后台 - 更新通知 DTO
 *
 * @author panda
 */
@Schema(description = "管理后台 - 更新通知 DTO")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSystemNotificationDTO {

    @Schema(description = "通知标题", requiredMode = Schema.RequiredMode.REQUIRED, example = "系统升级公告")
    @NotBlank(message = "通知标题不能为空")
    @Size(max = 200, message = "通知标题长度不能超过200个字符")
    private String title;

    @Schema(description = "公告栏目：notification_category 字典值", example = "system")
    @Size(max = 32, message = "公告栏目长度不能超过32个字符")
    private String category;

    @Schema(description = "公告摘要（选填，留空时由正文自动截取开头一段）", example = "本次升级将优化通知中心的消息聚合能力")
    @Size(max = 500, message = "公告摘要长度不能超过500个字符")
    private String summary;

    @Schema(description = "通知内容（纯文本/Markdown）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "通知内容不能为空")
    @Size(max = 4000, message = "通知内容长度不能超过4000个字符")
    private String content;

    @Schema(description = "优先级：NORMAL/IMPORTANT/URGENT", requiredMode = Schema.RequiredMode.REQUIRED, example = "NORMAL")
    @NotBlank(message = "优先级不能为空")
    private String priority;

    @Schema(description = "目标类型：ALL/ROLE/USER（旧参数；传 targetRules 时可不填）", example = "ALL")
    private String targetType;

    @Schema(description = "目标 ID 列表（targetType=ALL 时为空；ROLE 时填角色ID；USER 时填已存在的后台账号ID）", example = "[1, 2]")
    @Size(max = CommonConstant.MAX_BATCH_OPERATION_SIZE, message = "通知目标数量不能超过1000")
    private List<@Positive(message = "通知目标ID必须为正整数") Long> targetIds;

    @Schema(description = "发布范围规则段（一段段叠加；包含/排除；与 targetType/targetIds 二选一，优先规则）")
    @Size(max = 20, message = "规则段数不能超过20")
    private List<@Valid NotificationTargetRuleDTO> targetRules;

    @Schema(description = "跳转链接", example = "/system/notification")
    @Size(max = 500, message = "跳转链接长度不能超过500个字符")
    private String link;

    @Schema(description = "展示渠道：BOARD=公告栏，POPUP=登录弹窗，BANNER=顶部横幅，PINNED=置顶", example = "[\"BOARD\", \"PINNED\"]")
    @Size(max = 4, message = "展示渠道最多选择4项")
    private List<String> deliverChannels;

    @Schema(description = "阅读要求：0=无要求（缺省），1=必读，2=必读并回执", example = "0")
    @Min(value = 0, message = "阅读要求最小值为0")
    @Max(value = 2, message = "阅读要求最大值为2")
    private Integer readRequired;

    @Schema(description = "发布提醒渠道：INAPP=站内信，EMAIL=邮件，SMS=短信；逗号分隔，缺省 INAPP", example = "INAPP")
    @Size(max = 64, message = "发布提醒渠道长度不能超过64个字符")
    private String remindChannels;

    @Schema(description = "附件列表，最多10个")
    @Size(max = 10, message = "附件数量不能超过10个")
    private List<@Valid NotificationAttachmentDTO> attachments;

    @Schema(description = "定时发布开始时间（yyyy-MM-dd HH:mm:ss），status=3 时必填且必须晚于当前时间", example = "2026-11-20 09:00:00")
    @Size(max = 19, message = "定时发布开始时间格式不正确")
    private String publishTime;

    @Schema(description = "定时发布结束时间（yyyy-MM-dd HH:mm:ss），status=3 时必填且必须晚于开始时间；到达后自动过期", example = "2026-11-27 09:00:00")
    @Size(max = 19, message = "定时发布结束时间格式不正确")
    private String publishEndTime;

    @Schema(description = "状态：0=草稿，1=已发布，2=已撤回，3=未发布（定时等待）；4=已过期由系统自动计算，不接受手动设置", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "通知状态最小值为0")
    @Max(value = 3, message = "通知状态最大值为3")
    private Integer status;
}
