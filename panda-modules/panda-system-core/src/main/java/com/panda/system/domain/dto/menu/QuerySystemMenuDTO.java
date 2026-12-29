package com.panda.system.domain.dto.menu;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Schema(description = "管理后台 - 菜单列表 Request VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QuerySystemMenuDTO {
    @Schema(description = "菜单名称，模糊匹配", example = "芋道")
    private String name;

    @Schema(description = "展示状态", example = "1")
    private Integer status;
}
