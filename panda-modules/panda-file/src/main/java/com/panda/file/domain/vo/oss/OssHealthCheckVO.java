package com.panda.file.domain.vo.oss;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - OSS 健康检测结果 VO")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OssHealthCheckVO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "OSS 配置 ID")
    private Long id;

    @Schema(description = "配置名称")
    private String name;

    @Schema(description = "健康状态：0=未知，1=可用，2=不可用")
    private Integer healthStatus;

    @Schema(description = "是否检测成功")
    private Boolean success;

    @Schema(description = "脱敏后的检测消息")
    private String message;

    @Schema(description = "检测时间")
    private LocalDateTime checkTime;
}
