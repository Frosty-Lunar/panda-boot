package com.panda.system.domain.vo.view;

import java.util.List;
import java.util.Optional;

/**
 * 单元格内容的对齐方式。
 *
 * <p>数字列默认右对齐便于比较大小，但不强制：编码值由用户选择，
 * 前端再翻译成对应的 CSS 类，避免把任意类名写进视图。</p>
 */
public enum ViewColumnAlign {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right");

    private final String code;

    ViewColumnAlign(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static List<String> codes() {
        return List.of(values()).stream().map(ViewColumnAlign::code).toList();
    }

    public static Optional<ViewColumnAlign> of(String code) {
        return List.of(values()).stream()
                .filter(value -> value.code.equals(code))
                .findFirst();
    }
}
