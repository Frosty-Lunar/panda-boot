package com.panda.system.domain.vo.view;

import java.util.List;
import java.util.Optional;

/**
 * 页面视图列的字段类型。
 *
 * <p>前后端共用同一套编码：前端把它渲染成下拉选项，后端用它做白名单校验。</p>
 */
public enum ViewColumnFieldType {
    TEXT("text"),
    NUMBER("number"),
    DICT("dict"),
    STATUS("status"),
    /** 日期与日期时间合并为一种类型；是否显示时间由 dateFormat 决定 */
    DATE("date");

    private final String code;

    ViewColumnFieldType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static List<String> codes() {
        return List.of(values()).stream().map(ViewColumnFieldType::code).toList();
    }

    public static Optional<ViewColumnFieldType> of(String code) {
        return List.of(values()).stream()
                .filter(value -> value.code.equals(code))
                .findFirst();
    }
}
