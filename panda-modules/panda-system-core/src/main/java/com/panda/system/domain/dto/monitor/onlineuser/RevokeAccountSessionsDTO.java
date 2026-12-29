package com.panda.system.domain.dto.monitor.onlineuser;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
@Schema(description = "撤销指定后台账号的全部登录会话")
public class RevokeAccountSessionsDTO {
    @NotNull
    @Positive
    private Long userId;
}
