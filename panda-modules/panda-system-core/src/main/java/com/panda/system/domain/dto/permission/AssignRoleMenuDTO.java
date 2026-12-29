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

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.Set;

@Schema(description = "管理后台 - 分配角色菜单 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssignRoleMenuDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 7055878031153780742L;

    @Schema(description = "角色编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "角色编号不能为空")
    private Long roleId;

    @Schema(description = "菜单编号列表", example = "1,3,5")
    @Builder.Default
    @Size(max = 1_000, message = "单次最多分配1000个菜单")
    private Set<@Positive(message = "菜单编号必须为正整数") Long> menuIds = Collections.emptySet();
}
