package com.panda.system.domain.vo.role;

import com.panda.common.entity.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;


@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class SystemRoleVO extends BaseVO implements Serializable {
    @Serial
    private static final long serialVersionUID = 8064790418359181600L;
    @Schema(description = "角色名称")
    private String name;

    @Schema(description = "角色权限字符串")
    private String code;

    @Schema(description = "显示顺序")
    private Integer sort;

    @Schema(description = "角色状态，字典类型：common_status")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
