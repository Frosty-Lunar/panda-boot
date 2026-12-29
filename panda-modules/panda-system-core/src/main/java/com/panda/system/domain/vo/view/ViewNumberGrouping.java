package com.panda.system.domain.vo.view;

import java.util.List;
import java.util.Optional;

/**
 * 数字千分位分组方式。
 *
 * <p>值存编码，前端按编码选择 {@code Intl.NumberFormat} 的 useGrouping /
 * 区域选项，因此同一份视图在任何浏览器里分组行为一致。</p>
 */
public enum ViewNumberGrouping {
    /** 不分组：1234567.89 */
    NONE("none"),
    /** 按本地习惯分组：1,234,567.89 */
    AUTO("auto"),
    /** 千分位用逗号、小数点用点：1,234,567.89 */
    COMMA("comma"),
    /** 千分位用点、小数点用逗号：1.234.567,89 */
    DOT("dot"),
    /** 千分位用不换行空格、小数点用逗号：1 234 567,89 */
    SPACE("space");

    private final String code;

    ViewNumberGrouping(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static List<String> codes() {
        return List.of(values()).stream().map(ViewNumberGrouping::code).toList();
    }

    public static Optional<ViewNumberGrouping> of(String code) {
        return List.of(values()).stream()
                .filter(value -> value.code.equals(code))
                .findFirst();
    }
}
