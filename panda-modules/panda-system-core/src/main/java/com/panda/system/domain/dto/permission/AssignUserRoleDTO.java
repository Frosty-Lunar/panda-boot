package com.panda.system.domain.dto.permission;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.util.Collections;
import java.util.Set;

@Schema(description = "管理后台 - 分配用户角色 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssignUserRoleDTO implements Serializable {
    @Schema(description = "用户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "用户编号不能为空")
    private Long userId;

    @Schema(description = "角色编号列表", example = "1,3,5")
    @Builder.Default
    @Size(max = 1_000, message = "单次最多分配1000个角色")
    private Set<@Positive(message = "角色编号必须为正整数") Long> roleIds = Collections.emptySet();
}
