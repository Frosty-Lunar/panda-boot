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
 * 字典类型表
 */
@EqualsAndHashCode(callSuper = true)
@Schema(description = "字典类型表")
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_dict_type")
public class SystemDictType extends BaseEntity implements Serializable {
    @Schema(description = "中文字典名称")
    private String nameZhCn;

    @Schema(description = "英文字典名称")
    private String nameEn;

    @Schema(description = "字典类型编码")
    private String typeCode;

    @Schema(description = "状态（0正常 1停用）")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}