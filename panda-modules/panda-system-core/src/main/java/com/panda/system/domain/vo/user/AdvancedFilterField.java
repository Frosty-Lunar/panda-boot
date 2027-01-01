package com.panda.system.domain.vo.user;

/**
 * 用户列表高级查询中可供筛选的字段。
 */
public record AdvancedFilterField(
        /** 前端提交高级查询时使用的字段名 */
        String field,
        /** 字段类型：TEXT / NUMBER / DATETIME，决定可用的运算符与值格式 */
        String type) {
}
