package com.panda.common.entity;

import com.panda.common.constant.CommonConstant;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量资源操作的 ID 请求体。
 */
@Schema(description = "批量资源操作 ID 请求")
public record BatchIdsRequest(
        @Schema(description = "待操作资源 ID", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotEmpty(message = "待操作ID不能为空")
        @Size(max = CommonConstant.MAX_BATCH_OPERATION_SIZE,
                message = "单次最多操作" + CommonConstant.MAX_BATCH_OPERATION_SIZE + "条记录")
        List<@NotNull(message = "待操作ID不能为空") @Positive(message = "待操作ID必须为正整数") Long> ids) {
}
