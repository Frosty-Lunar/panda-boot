package com.panda.system.domain.vo.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 管理端登录响应
 *
 * @author Panda
 */
@Schema(description = "管理端登录响应")
@Data
@AllArgsConstructor
public class SystemLoginResponse {

    @Schema(description = "访问令牌")
    private String accessToken;

    @Schema(description = "Token 过期时间（秒）")
    private Long expiresTime;

    @Schema(description = "刷新令牌（accessToken 过期后用于换取新登录态）")
    private String refreshToken;
}