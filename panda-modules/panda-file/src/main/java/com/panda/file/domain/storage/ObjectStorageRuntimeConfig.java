package com.panda.file.domain.storage;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 存储提供者运行时配置快照。敏感根路径和凭据仅在后端存储边界内传递。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObjectStorageRuntimeConfig {

    public static final int STATUS_ENABLED = 0;
    public static final int STATUS_DISABLED = 1;
    public static final int HEALTH_UNKNOWN = 0;
    public static final int HEALTH_AVAILABLE = 1;
    public static final int HEALTH_UNAVAILABLE = 2;
    public static final String STORAGE_TYPE_S3_COMPATIBLE = "S3_COMPATIBLE";
    public static final String STORAGE_TYPE_LOCAL_FILESYSTEM = "LOCAL_FILESYSTEM";

    private Long id;
    private String name;
    private String storageType;
    private String endpoint;
    private String region;
    private String accessKeyId;
    private String accessKeySecret;
    private String bucketName;
    private String pathPrefix;
    private String publicBaseUrl;
    private Boolean pathStyleAccessEnabled;
    private String localRootPath;
    private Integer priority;
    private Integer status;
    private Boolean active;
    private Integer healthStatus;
    private LocalDateTime lastCheckTime;
    private Integer failureCount;
}