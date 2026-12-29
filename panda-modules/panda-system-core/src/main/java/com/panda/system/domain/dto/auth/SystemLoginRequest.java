package com.panda.system.domain.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理端登录请求
 *
 * @author Panda
 */
@Schema(description = "管理端登录请求")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SystemLoginRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度为3-20个字符")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "用户名只能包含字母、数字和下划线")
    @Schema(description = "用户名")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Schema(description = "密码")
    private String password;

    @Size(max = 64, message = "设备标识过长")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "设备标识格式非法")
    @Schema(description = "浏览器设备标识：同一浏览器持久存储，同设备重登/刷新时替换旧会话")
    private String deviceId;
}