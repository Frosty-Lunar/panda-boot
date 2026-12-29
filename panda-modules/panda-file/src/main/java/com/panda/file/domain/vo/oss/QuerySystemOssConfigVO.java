package com.panda.file.domain.vo.oss;

import com.panda.common.entity.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - OSS 配置列表 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QuerySystemOssConfigVO extends BaseVO {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置名称")
    private String name;

    @Schema(description = "存储类型")
    private String storageType;

    @Schema(description = "Endpoint")
    private String endpoint;

    @Schema(description = "Region")
    private String region;

    @Schema(description = "Access Key ID")
    private String accessKeyId;

    @Schema(description = "Secret 是否已配置")
    private Boolean secretConfigured;

    @Schema(description = "Bucket 名称")
    private String bucketName;

    @Schema(description = "路径前缀")
    private String pathPrefix;

    @Schema(description = "公开访问基础地址")
    private String publicBaseUrl;

    @Schema(description = "是否启用 path-style 访问")
    private Boolean pathStyleAccessEnabled;

    @Schema(description = "优先级")
    private Integer priority;

    @Schema(description = "状态：0=启用，1=停用")
    private Integer status;

    @Schema(description = "是否为唯一活动存储")
    private Boolean active;

    @Schema(description = "本地根目录是否已配置")
    private Boolean localRootConfigured;

    @Schema(description = "健康状态：0=未知，1=可用，2=不可用")
    private Integer healthStatus;

    @Schema(description = "最近检测时间")
    private LocalDateTime lastCheckTime;

    @Schema(description = "最近成功时间")
    private LocalDateTime lastSuccessTime;

    @Schema(description = "最近失败时间")
    private LocalDateTime lastFailureTime;

    @Schema(description = "连续失败次数")
    private Integer failureCount;

    @Schema(description = "脱敏后的最近错误")
    private String lastErrorMessage;

    @Schema(description = "备注")
    private String remark;
}
