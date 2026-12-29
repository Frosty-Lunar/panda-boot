package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

/**
 * 角色和菜单关联表
 */
@Schema(description="角色和菜单关联表")
@Getter
@Setter
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_role_menu")
public class SystemRoleMenu extends BaseEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 9090961361510668042L;
    @Schema(description="角色ID")
    private Long roleId;

    @Schema(description="菜单ID")
    private Long menuId;
}