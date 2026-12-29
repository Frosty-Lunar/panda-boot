package com.panda.config.web;

import com.panda.common.query.AdvancedQueryConverter;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 列表页公共 Web 配置。
 *
 * 日志类列表接口用 GET 提交，高级查询条件是一段 JSON 字符串，
 * 这里注册转换器让它能直接绑定成 {@code AdvancedQuery}，
 * 各 Controller 不必为每个接口单独写解析逻辑。
 */
@Configuration
public class AdvancedQueryWebConfig implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new AdvancedQueryConverter());
    }
}
