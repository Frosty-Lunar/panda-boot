package com.panda.system.domain.dto.monitor.onlineuser;

import com.panda.security.auth.SystemSessionManager;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "撤销指定后台登录会话")
public class RevokeSessionDTO {
    @NotBlank
    @Size(max = 80)
    @Pattern(regexp = SystemSessionManager.SESSION_ID_REGEX, message = "会话编号格式不正确")
    private String sessionId;
}
