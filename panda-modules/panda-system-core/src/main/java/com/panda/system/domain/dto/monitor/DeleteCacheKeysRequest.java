package com.panda.system.domain.dto.monitor;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 批量删除缓存键请求")
@Data
public class DeleteCacheKeysRequest {

    @Schema(description = "待删除的缓存键", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "待删除缓存键不能为空")
    @Size(max = 1000, message = "单次最多删除1000个缓存键")
    private List<@NotBlank(message = "缓存键不能为空") @Size(max = 512, message = "缓存键长度不能超过512个字符") String> keys;
}
