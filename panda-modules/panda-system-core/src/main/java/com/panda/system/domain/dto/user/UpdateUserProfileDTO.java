package com.panda.system.domain.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 更新个人信息 DTO
 */
@Data
@Schema(description = "更新个人信息请求")
public class UpdateUserProfileDTO {

    @Schema(description = "真实姓名")
    private String realName;

    @Schema(description = "用户邮箱")
    @Email(message = "邮箱格式不正确")
    private String email;

    @Schema(description = "手机号码")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号码格式不正确")
    private String mobile;

    @Schema(description = "用户性别", example = "1")
    private Integer sex;

    @Schema(description = "备注")
    private String remark;
}
