package com.panda.system.domain.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理端刷新登录态请求
 *
 * @author Panda
 */
@Schema(description = "管理端刷新登录态请求")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SystemRefreshRequest {

    @Schema(description = "刷新令牌", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "刷新令牌不能为空")
    private String refreshToken;

    @Size(max = 64, message = "设备标识过长")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "设备标识格式非法")
    @Schema(description = "浏览器设备标识：同设备刷新时替换旧会话")
    private String deviceId;
}
