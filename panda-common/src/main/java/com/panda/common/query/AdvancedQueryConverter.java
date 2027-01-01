package com.panda.common.query;

import org.springframework.core.convert.converter.Converter;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET 请求里把高级查询条件绑定成 {@link AdvancedQuery}。
 *
 * 日志类列表接口用 GET，前端把高级查询整体序列化成 JSON 字符串放在
 * {@code advancedQuery} 参数上。拒绝非法输入，避免在没有筛选条件时执行查询。
 */
public class AdvancedQueryConverter implements Converter<String, AdvancedQuery> {
    private static final int MAX_JSON_LENGTH = 512 * 1024;
    private static final ObjectReader READER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build()
            .readerFor(AdvancedQuery.class);

    @Override
    public AdvancedQuery convert(String source) {
        if (source == null || source.isBlank()) {
            return null;
        }
        String text = source.trim();
        if (source.length() > MAX_JSON_LENGTH || !text.startsWith("{")) {
            throw new IllegalArgumentException("高级查询格式无效");
        }
        try {
            return READER.readValue(text);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("高级查询格式无效", exception);
        }
    }
}
