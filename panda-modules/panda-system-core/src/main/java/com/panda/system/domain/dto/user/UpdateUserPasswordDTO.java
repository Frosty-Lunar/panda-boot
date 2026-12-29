package com.panda.system.domain.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Schema(description = "管理后台 - 重置用户密码 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateUserPasswordDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 7945842691421610612L;
    @NotNull(message = "用户编号不能为空")
    @Schema(description = "用户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @NotBlank(message = "密码不能为空！")
    @Schema(description = "密码")
    private String password;

}
