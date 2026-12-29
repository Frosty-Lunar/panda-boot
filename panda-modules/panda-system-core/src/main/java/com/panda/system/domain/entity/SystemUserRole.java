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
 * 用户和角色关联表
 */
@Schema(description = "用户和角色关联表")
@Getter
@Setter
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_user_role")
public class SystemUserRole extends BaseEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 4543742340231406656L;
    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "角色ID")
    private Long roleId;
}