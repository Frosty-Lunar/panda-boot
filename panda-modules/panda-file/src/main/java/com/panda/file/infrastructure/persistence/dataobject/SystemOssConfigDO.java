package com.panda.file.infrastructure.persistence.dataobject;

import com.mybatisflex.annotation.Table;
import com.panda.framework.entity.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 系统存储配置数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_oss_config")
public class SystemOssConfigDO extends BaseDO {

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

    private LocalDateTime lastSuccessTime;

    private LocalDateTime lastFailureTime;

    private Integer failureCount;

    private String lastErrorMessage;

    private String remark;
}
