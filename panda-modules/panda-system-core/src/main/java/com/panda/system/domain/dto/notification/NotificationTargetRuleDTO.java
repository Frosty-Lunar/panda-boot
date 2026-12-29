package com.panda.system.domain.dto.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 发布范围规则段 DTO（对齐 Panis「添加规则」：一段段规则叠加）
 *
 * @author panda
 */
@Schema(description = "发布范围规则段")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class NotificationTargetRuleDTO {

    @Schema(description = "规则方式：INCLUDE=包含，EXCLUDE=排除", requiredMode = Schema.RequiredMode.REQUIRED, example = "INCLUDE")
    private String mode;

    @Schema(description = "规则目标类型：ALL=全体成员，ROLE=角色，USER=指定用户", requiredMode = Schema.RequiredMode.REQUIRED, example = "ROLE")
    private String targetType;

    @Schema(description = "目标 ID 列表（ROLE 填角色ID；USER 填账号ID；ALL 时忽略）", example = "[1, 2]")
    private List<Long> ids;
}
