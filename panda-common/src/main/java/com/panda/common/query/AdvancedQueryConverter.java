package com.panda.common.query;

import cn.hutool.json.JSONUtil;
import org.springframework.core.convert.converter.Converter;

/**
 * GET 请求里把高级查询条件绑定成 {@link AdvancedQuery}。
 *
 * 日志类列表接口用 GET，前端把高级查询整体序列化成 JSON 字符串放在
 * {@code advancedQuery} 参数上。非法输入返回 null 而不是抛异常，
 * 避免一个脏参数把整页查询打成 400。
 */
public class AdvancedQueryConverter implements Converter<String, AdvancedQuery> {

    @Override
    public AdvancedQuery convert(String source) {
        if (source == null || source.isBlank()) {
            return null;
        }
        String text = source.trim();
        if (!text.startsWith("{")) {
            return null;
        }
        try {
            return JSONUtil.toBean(text, AdvancedQuery.class);
        } catch (Exception exception) {
            return null;
        }
    }
}
