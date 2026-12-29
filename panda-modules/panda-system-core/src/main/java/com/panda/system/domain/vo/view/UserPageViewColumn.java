package com.panda.system.domain.vo.view;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 用户页面视图中的单个列配置。
 *
 * <p>字段由 {@code UserPageViewTemplatePolicy} 做白名单校验，避免把任意前端状态落库。
 * 格式相关字段都存编码而不是格式化字符串：展示逻辑由前端按编码实现，
 * 后端只保证取值在可控集合内，因此落库内容不会变成可执行或任意文本。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserPageViewColumn(
        Boolean visible,
        String displayName,
        String fieldType,
        String dictType,
        Integer width,
        /** 数字类型的展示小数位，0-6；未设置时按数据本身展示 */
        Integer decimals,
        /** 日期 / 日期时间的展示格式，取值见 {@link ViewDateFormat} */
        String dateFormat,
        /** 数字千分位分隔符编码，取值见 {@link ViewNumberGrouping} */
        String numberGrouping,
        /** 数字倍数，用于单位换算（如分转元传 100）；只接受有限的正数 */
        Double numberScale,
        /** 单元格对齐，取值见 {@link ViewColumnAlign} */
        String align,
        /** 展示前缀，最长 16 字符，例如 "¥" */
        String prefix,
        /** 展示后缀，最长 16 字符，例如 "元" */
        String suffix) {
}
