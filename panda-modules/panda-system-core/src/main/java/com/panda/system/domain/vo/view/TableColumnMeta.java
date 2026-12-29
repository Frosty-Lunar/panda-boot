package com.panda.system.domain.vo.view;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 数据库表列的物理元数据，用于给页面视图的字段类型提供默认值。
 *
 * <p>只暴露判断展示所需的最小信息：列名、驱动上报的数据类型、小数位与注释。
 * 不返回长度、是否可空等与展示无关的细节，避免把库表结构透出去。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TableColumnMeta(
        /** 列名（下划线形式，与用户页 pageKey 对应的表字段一致） */
        String columnName,
        /** JDBC 数据类型名，如 varchar / int / decimal / datetime */
        String dataType,
        /** 小数位；整型与字符型为 0 或 null */
        Integer numericScale,
        /** 列注释，便于在设置面板里作为提示 */
        String columnComment,
        /** 按类型推断出的默认字段类型，取值与 {@code UserPageViewColumn.fieldType} 相同 */
        String suggestedFieldType,
        /** 按类型推断出的默认日期格式，仅日期时间类有值 */
        String suggestedDateFormat) {
}
