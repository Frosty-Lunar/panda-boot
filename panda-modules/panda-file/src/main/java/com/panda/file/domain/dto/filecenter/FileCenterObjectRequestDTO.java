package com.panda.file.domain.dto.filecenter;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "文件中心对象内容请求")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCenterObjectRequestDTO {

    @NotNull(message = "存储配置 ID 不能为空")
    @Positive(message = "存储配置 ID 必须为正数")
    private Long storageConfigId;

    @NotNull(message = "对象 key 不能为空")
    private String objectKey;
}
