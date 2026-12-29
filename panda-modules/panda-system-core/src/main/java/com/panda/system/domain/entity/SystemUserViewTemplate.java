package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

/**
 * 当前账号绑定的页面视图模板。
 *
 * <p>每个用户、每个页面只保存一条当前模板；该表不承载主题、布局等界面偏好。</p>
 */
@Schema(description = "用户页面视图模板表")
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_user_view_template")
public class SystemUserViewTemplate extends BaseEntity {
    @Schema(description = "用户 ID")
    private Long userId;

    @Schema(description = "页面标识")
    private String pageKey;

    @Schema(description = "页面视图配置（JSON）")
    private String viewConfig;

    @Schema(description = "配置结构版本")
    private Integer schemaVersion;
}
