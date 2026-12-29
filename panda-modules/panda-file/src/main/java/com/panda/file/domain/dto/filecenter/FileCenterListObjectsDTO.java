package com.panda.file.domain.dto.filecenter;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "文件中心对象列表请求")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCenterListObjectsDTO {

    @NotNull(message = "存储配置 ID 不能为空")
    @Positive(message = "存储配置 ID 必须为正数")
    private Long storageConfigId;

    @NotNull(message = "目录不能为空")
    private String directory;

    private String namePrefix;

    @Size(max = 8192, message = "continuationToken 过长")
    private String continuationToken;

    @Min(value = 10, message = "pageSize 不能小于 10")
    @Max(value = 200, message = "pageSize 不能大于 200")
    private Integer pageSize;
}
