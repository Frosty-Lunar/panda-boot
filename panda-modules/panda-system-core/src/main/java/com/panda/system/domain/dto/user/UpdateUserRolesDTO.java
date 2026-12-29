package com.panda.system.domain.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.Set;

@Schema(description = "管理后台 - 更新用户角色 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateUserRolesDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = -4956421643568212431L;

    @Schema(description = "角色编号列表", example = "1,3,5")
    @Builder.Default
    @Size(max = 1_000, message = "单次最多分配1000个角色")
    private Set<@Positive(message = "角色编号必须为正整数") Long> roleIds = Collections.emptySet();
}
