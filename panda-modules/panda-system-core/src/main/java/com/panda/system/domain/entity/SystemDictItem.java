package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;

/**
 * 字典数据表
 */
@EqualsAndHashCode(callSuper = true)
@Schema(description = "字典数据表")
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_dict_item")
public class SystemDictItem extends BaseEntity implements Serializable {
    @Schema(description = "字典类型ID")
    private Long dictTypeId;

    @Schema(description = "字典排序")
    private Integer sort;

    @Schema(description = "中文字典标签")
    private String labelZhCn;

    @Schema(description = "英文字典标签")
    private String labelEn;

    @Schema(description = "字典键值")
    private String value;

    @Schema(description = "标签类型")
    private String tagType;

    @Schema(description = "状态（0正常 1停用）")
    private Integer status;

    @Schema(description = "颜色类型")
    private String colorType;

    @Schema(description = "css 样式")
    private String cssClass;

    @Schema(description = "备注")
    private String remark;
}