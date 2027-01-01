package com.panda.system.infrastructure.persistence.dataobject;

import com.mybatisflex.annotation.Table;
import com.panda.framework.entity.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

/**
 * 菜单表数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_menu")
public class SystemMenuDO extends BaseDO {

    private String name;

    private String titleZhCn;

    private String titleEn;

    private String permission;

    private Integer type;

    private String groupCode;

    private Integer sort;

    private Long parentId;

    private String path;

    private String icon;

    private String component;

    private String componentName;

    private Integer status;

    private Boolean visible;

    private Boolean keepAlive;

    private String redirect;

    private String activePath;

    private String link;

    private String iframeSrc;

    private Boolean affix;

    private String badge;

    private String badgeType;

    private Boolean hideBreadcrumb;

    private Boolean alwaysShow;
}
