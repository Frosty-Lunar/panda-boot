package com.panda.file.domain.dto.oss;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Schema(description = "管理后台 - 更新 OSS 配置 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSystemOssConfigDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "主 MinIO")
    @NotBlank(message = "配置名称不能为空")
    @Size(max = 100, message = "配置名称长度不能超过100个字符")
    private String name;

    @Schema(description = "存储类型", example = "S3_COMPATIBLE")
    @Size(max = 32, message = "存储类型长度不能超过32个字符")
    private String storageType;

    @Schema(description = "Endpoint")
    @Size(max = 255, message = "Endpoint 长度不能超过255个字符")
    private String endpoint;

    @Schema(description = "Region")
    @Size(max = 64, message = "Region 长度不能超过64个字符")
    private String region;

    @Schema(description = "Access Key ID")
    @Size(max = 255, message = "Access Key ID 长度不能超过255个字符")
    private String accessKeyId;

    @Schema(description = "Access Key Secret，留空表示不修改")
    @Size(max = 1024, message = "Access Key Secret 长度不能超过1024个字符")
    private String accessKeySecret;

    @Schema(description = "Bucket 名称")
    @Size(max = 128, message = "Bucket 名称长度不能超过128个字符")
    private String bucketName;

    @Schema(description = "路径前缀")
    @Size(max = 255, message = "路径前缀长度不能超过255个字符")
    private String pathPrefix;

    @Schema(description = "公开访问基础地址")
    @Size(max = 512, message = "公开访问基础地址长度不能超过512个字符")
    private String publicBaseUrl;

    @Schema(description = "是否启用 path-style 访问", example = "true")
    private Boolean pathStyleAccessEnabled;

    @Schema(description = "新的本地文件系统根目录；留空表示不修改")
    @Size(max = 1024, message = "本地根目录长度不能超过1024个字符")
    private String localRootPath;

    @Schema(description = "内部排序优先级；省略时保留原值", example = "0")
    @Min(value = 0, message = "优先级不能小于0")
    private Integer priority;

    @Schema(description = "状态：0=启用，1=停用", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "备注")
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;
}
