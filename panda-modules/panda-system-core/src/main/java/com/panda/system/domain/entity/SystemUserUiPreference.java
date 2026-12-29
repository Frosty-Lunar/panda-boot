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
 * 用户界面偏好表（皮肤、布局、通用设置独立存储；云端为权威，读取经二级缓存）。
 */
@Schema(description = "用户界面偏好表")
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_user_ui_preference")
public class SystemUserUiPreference extends BaseEntity {
    @Schema(description = "用户 ID")
    private Long userId;

    @Schema(description = "皮肤 ID")
    private String skinId;

    @Schema(description = "布局偏好（JSON）")
    private String layoutConfig;

    @Schema(description = "通用偏好（JSON）")
    private String generalConfig;

    @Schema(description = "文档结构版本")
    private Integer schemaVersion;
}
