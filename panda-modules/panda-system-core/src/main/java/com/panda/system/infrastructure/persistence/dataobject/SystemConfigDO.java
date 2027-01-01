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
 * SystemConfig 表数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_config")
public class SystemConfigDO extends BaseDO {

    private String configGroup;

    private String configKey;

    private String configValue;

    private String description;
}
