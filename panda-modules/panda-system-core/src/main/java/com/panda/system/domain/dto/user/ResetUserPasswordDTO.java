package com.panda.system.domain.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
public class ResetUserPasswordDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 7945842691421610612L;

    @NotBlank(message = "密码不能为空！")
    @Schema(description = "密码", requiredMode = Schema.RequiredMode.REQUIRED)
    private String password;
}
