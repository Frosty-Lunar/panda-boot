package com.panda.file.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "系统存储配置")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_oss_config")
public class SystemOssConfig extends BaseEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置名称")
    private String name;

    @Schema(description = "存储类型：S3_COMPATIBLE、LOCAL_FILESYSTEM")
    private String storageType;

    @Schema(description = "S3 兼容 endpoint")
    private String endpoint;

    @Schema(description = "S3 签名区域")
    private String region;

    @Schema(description = "S3 Access Key ID")
    private String accessKeyId;

    @Schema(description = "S3 Access Key Secret，仅入库不回显")
    private String accessKeySecret;

    @Schema(description = "S3 存储桶名称")
    private String bucketName;

    @Schema(description = "S3 文件路径前缀")
    private String pathPrefix;

    @Schema(description = "S3 公开访问基础地址")
    private String publicBaseUrl;

    @Schema(description = "是否启用 S3 path-style 访问")
    private Boolean pathStyleAccessEnabled;

    @Schema(description = "本地文件系统受控根目录，仅内部运行时使用")
    private String localRootPath;

    @Schema(description = "排序优先级，不决定活动存储")
    private Integer priority;

    @Schema(description = "状态：0=启用，1=停用")
    private Integer status;

    @Schema(description = "是否为唯一活动上传存储")
    private Boolean active;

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