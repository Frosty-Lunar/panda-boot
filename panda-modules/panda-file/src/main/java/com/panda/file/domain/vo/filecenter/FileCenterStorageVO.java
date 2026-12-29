package com.panda.file.domain.vo.filecenter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCenterStorageVO {
    private Long id;
    private String name;
    private String storageType;
    private String endpointHost;
    private String bucketName;
    private String pathPrefix;
    private Integer status;
    private Boolean active;
    private Integer healthStatus;
    private LocalDateTime lastCheckTime;
    private FileCenterCapabilitiesVO capabilities;
}
