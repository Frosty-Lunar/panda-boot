package com.panda.system.domain.dto.auth;

import com.panda.common.validation.Telephone;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新个人信息请求
 *
 * @author Panda
 */
@Schema(description = "更新个人信息请求")
@Data
public class UpdateProfileRequest {

    @Schema(description = "真实姓名", maxLength = 30)
    @Size(max = 30, message = "真实姓名长度不能超过30个字符")
    private String realName;

    @Schema(description = "邮箱", maxLength = 50)
    @Email(message = "邮箱格式不正确")
    @Size(max = 50, message = "邮箱长度不能超过50个字符")
    private String email;

    @Schema(description = "手机号", maxLength = 11)
    @Telephone
    private String mobile;

    @Schema(description = "头像地址", maxLength = 255)
    @Size(max = 255, message = "头像地址长度不能超过255个字符")
    private String avatar;

    @Schema(description = "性别（0未知 1男 2女）")
    private Integer sex;

    @Schema(description = "联系地址", maxLength = 255)
    @Size(max = 255, message = "联系地址长度不能超过255个字符")
    private String contactAddress;

    @Schema(description = "个人介绍", maxLength = 500)
    @Size(max = 500, message = "个人介绍长度不能超过500个字符")
    private String introduction;
}
