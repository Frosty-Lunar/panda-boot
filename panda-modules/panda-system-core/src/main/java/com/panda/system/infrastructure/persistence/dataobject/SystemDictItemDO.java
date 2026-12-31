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
 * 字典项表数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_dict_item")
public class SystemDictItemDO extends BaseDO {

    private Long dictTypeId;

    private Integer sort;

    private String labelZhCn;

    private String labelEn;

    private String value;

    private String tagType;

    private Integer status;

    private String colorType;

    private String cssClass;

    private String remark;
}
