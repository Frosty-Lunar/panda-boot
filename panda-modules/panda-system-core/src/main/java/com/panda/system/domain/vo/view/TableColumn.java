package com.panda.system.domain.vo.view;

/**
 * 库表列的物理元数据，由仓储从 information_schema 读出，尚未推断展示类型。
 */
public record TableColumn(
        /** 列名（下划线形式） */
        String columnName,
        /** JDBC 数据类型名，如 varchar / int / decimal / datetime */
        String dataType,
        /** 小数位；整型与字符型为 0 或 null */
        Integer numericScale,
        /** 列注释 */
        String columnComment) {
}
