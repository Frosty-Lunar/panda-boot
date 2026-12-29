package com.panda.system.domain.dto.menu;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Schema(description = "管理后台 - 编辑菜单 Request VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSystemMenuDTO {

    @Schema(description = "主键", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "主键不能为空")
    private Long id;

    @Schema(description = "菜单名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "概览")
    @NotBlank(message = "菜单名称不能为空")
    @Size(max = 50, message = "菜单名称长度不能超过50个字符")
    private String name;

    @Schema(description = "菜单中文标题", example = "仪表盘")
    @Size(max = 50, message = "菜单中文标题长度不能超过50个字符")
    private String titleZhCn;

    @Schema(description = "菜单英文标题", example = "Dashboard")
    @Size(max = 100, message = "菜单英文标题长度不能超过100个字符")
    private String titleEn;

    @Schema(description = "权限标识,仅菜单类型为按钮时，才需要传递", example = "sys:menu:add")
    @Size(max = 100)
    private String permission;

    @Schema(description = "类型，参见 MenuTypeEnum 枚举类", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "菜单类型不能为空")
    private Integer type;

    @Schema(description = "菜单分组，字典类型：system_menu_group", example = "common")
    @Size(max = 50, message = "菜单分组长度不能超过50个字符")
    private String groupCode;

    @Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "显示顺序不能为空")
    private Integer sort;

    @Schema(description = "父菜单 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "父菜单 ID 不能为空")
    private Long parentId;

    @Schema(description = "路由地址,仅菜单类型为菜单或者目录时，才需要传", example = "post")
    @Size(max = 200, message = "路由地址不能超过200个字符")
    private String path;

    @Schema(description = "菜单图标,仅菜单类型为菜单或者目录时，才需要传", example = "/menu/list")
    private String icon;

    @Schema(description = "组件路径,仅菜单类型为菜单时，才需要传", example = "system/post/index")
    @Size(max = 200, message = "组件路径不能超过255个字符")
    private String component;

    @Schema(description = "组件名", example = "SystemUser")
    private String componentName;

    @Schema(description = "状态，字典类型：common_status", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "重定向路径", example = "/system/menu")
    @Size(max = 255, message = "重定向路径不能超过255个字符")
    private String redirect;

    @Schema(description = "激活菜单路径", example = "/system/user")
    @Size(max = 255, message = "激活菜单路径不能超过255个字符")
    private String activePath;

    @Schema(description = "外链地址", example = "https://example.com")
    @Size(max = 500, message = "外链地址不能超过500个字符")
    private String link;

    @Schema(description = "iframe 地址", example = "https://example.com/embed")
    @Size(max = 500, message = "iframe 地址不能超过500个字符")
    private String iframeSrc;

    @Schema(description = "是否固定标签", example = "false")
    private Boolean affix;

    @Schema(description = "菜单徽标", example = "new")
    @Size(max = 50, message = "菜单徽标不能超过50个字符")
    private String badge;

    @Schema(description = "菜单徽标类型", example = "dot")
    @Size(max = 20, message = "菜单徽标类型不能超过20个字符")
    private String badgeType;

    @Schema(description = "是否隐藏面包屑", example = "false")
    private Boolean hideBreadcrumb;

    @Schema(description = "是否可见", example = "false")
    private Boolean visible;

    @Schema(description = "是否缓存", example = "false")
    private Boolean keepAlive;

    @Schema(description = "是否总是显示", example = "false")
    private Boolean alwaysShow;
}
