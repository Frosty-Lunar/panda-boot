package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色信息表
 */
@Schema(description = "角色信息表")
@Getter
@Setter
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_role")
public class SystemRole extends BaseEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 8064790418359181600L;
    @Schema(description = "角色名称")
    private String name;

    @Schema(description = "角色权限字符串")
    private String code;

    @Schema(description = "显示顺序")
    private Integer sort;

    @Schema(description = "角色类型，字典类型：role_type")
    private Integer type;

    @Schema(description = "角色状态（0正常 1停用）")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
