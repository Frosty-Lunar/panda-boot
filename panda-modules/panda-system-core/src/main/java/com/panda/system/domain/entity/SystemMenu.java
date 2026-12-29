package com.panda.system.domain.entity;


import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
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
@Table(value = "system_menu")
public class SystemMenu extends BaseEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 5903076859595659769L;

    @Schema(title = "菜单名称")
    private String name;

    @Schema(title = "菜单中文标题")
    private String titleZhCn;

    @Schema(title = "菜单英文标题")
    private String titleEn;

    @Schema(title = "权限标识")
    private String permission;

    @Schema(title = "菜单类型")
    private Integer type;

    @Schema(title = "菜单分组，字典类型：system_menu_group")
    private String groupCode;

    @Schema(title = "显示顺序")
    private Integer sort;

    @Schema(title = "父菜单ID")
    private Long parentId;

    @Schema(title = "路由地址")
    private String path;

    @Schema(title = "菜单图标")
    private String icon;

    @Schema(title = "组件路径")
    private String component;

    @Schema(title = "组件名")
    private String componentName;

    @Schema(title = "菜单状态")
    private Integer status;

    @Schema(title = "是否可见")
    private Boolean visible;

    @Schema(title = "是否缓存")
    private Boolean keepAlive;

    @Schema(title = "重定向路径")
    private String redirect;

    @Schema(title = "激活菜单路径")
    private String activePath;

    @Schema(title = "外链地址")
    private String link;

    @Schema(title = "iframe 地址")
    private String iframeSrc;

    @Schema(title = "是否固定标签")
    private Boolean affix;

    @Schema(title = "菜单徽标")
    private String badge;

    @Schema(title = "菜单徽标类型")
    private String badgeType;

    @Schema(title = "是否隐藏面包屑")
    private Boolean hideBreadcrumb;

    @Schema(title = "是否总是显示")
    private Boolean alwaysShow;
}