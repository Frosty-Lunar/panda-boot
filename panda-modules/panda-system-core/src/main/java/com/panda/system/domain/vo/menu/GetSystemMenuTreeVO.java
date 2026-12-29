package com.panda.system.domain.vo.menu;

import com.panda.common.entity.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class GetSystemMenuTreeVO extends BaseVO implements Serializable {
    @Schema(description = "父菜单 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long parentId;

    @Schema(description = "菜单名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "菜单中文标题")
    private String titleZhCn;

    @Schema(description = "菜单英文标题")
    private String titleEn;

    @Schema(description = "菜单分组，字典类型：system_menu_group", example = "common")
    private String groupCode;

    @Schema(description = "显示顺序")
    private Integer sort;

    @Schema(description = "路由地址,仅菜单类型为菜单或者目录时，才需要传", example = "post")
    private String path;

    @Schema(description = "组件路径,仅菜单类型为菜单时，才需要传", example = "system/post/index")
    private String component;

    @Schema(description = "组件名", example = "SystemUser")
    private String componentName;

    @Schema(description = "菜单图标,仅菜单类型为菜单或者目录时，才需要传", example = "/menu/list")
    private String icon;

    @Schema(description = "重定向路径")
    private String redirect;

    @Schema(description = "激活菜单路径")
    private String activePath;

    @Schema(description = "外链地址")
    private String link;

    @Schema(description = "iframe 地址")
    private String iframeSrc;

    @Schema(description = "是否固定标签")
    private Boolean affix;

    @Schema(description = "菜单徽标")
    private String badge;

    @Schema(description = "菜单徽标类型")
    private String badgeType;

    @Schema(description = "是否隐藏面包屑")
    private Boolean hideBreadcrumb;

    @Schema(description = "是否可见", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    private Boolean visible;

    @Schema(description = "是否缓存", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
    private Boolean keepAlive;

    @Schema(description = "是否总是显示", example = "false")
    private Boolean alwaysShow;

    /**
     * 子路由
     */
    private List<GetSystemMenuTreeVO> children;
}
