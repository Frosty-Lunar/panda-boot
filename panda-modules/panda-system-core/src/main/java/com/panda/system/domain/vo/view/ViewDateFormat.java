package com.panda.system.domain.vo.view;

import java.util.List;
import java.util.Optional;

/**
 * 页面视图里日期 / 日期时间列可选的展示格式。
 *
 * <p>存的是枚举编码而不是 pattern，避免前端把任意格式串写进库：
 * 展示行为由前端按编码映射到具体格式化函数。</p>
 */
public enum ViewDateFormat {
    /** 仅日期：2026-03-04 */
    DATE("date"),
    /** 仅日期，斜杠分隔：2026/03/04 */
    DATE_SLASH("dateSlash"),
    /** 仅日期，中文：2026年03月04日 */
    DATE_CN("dateCn"),
    /** 日期 + 时分：2026-03-04 15:30 */
    DATE_TIME_MINUTE("dateTimeMinute"),
    /** 日期 + 时分秒：2026-03-04 15:30:45 */
    DATE_TIME("dateTime"),
    /** 仅时分：15:30 */
    TIME("time");

    private final String code;

    ViewDateFormat(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static List<String> codes() {
        return List.of(values()).stream().map(ViewDateFormat::code).toList();
    }

    public static Optional<ViewDateFormat> of(String code) {
        return List.of(values()).stream()
                .filter(value -> value.code.equals(code))
                .findFirst();
    }
}
