package com.panda.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.application.service.auth.UserPageViewTemplatePolicy;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserPageViewTemplatePolicyTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final UserPageViewTemplatePolicy policy = new UserPageViewTemplatePolicy(mapper);

    @Test
    void readsLegacyTemplateWithoutQueryModeAsBasic() {
        var template = policy.parse(mapper.writeValueAsBytes(Map.of(
                "schemaVersion", 1,
                "queryFields", Map.of("username", true),
                "columns", Map.of(),
                "order", List.of("username"))));

        assertEquals("basic", template.queryMode());
        assertEquals(List.of("username"), template.order());
    }

    @Test
    void acceptsAdvancedQueryMode() {
        var template = policy.parse(mapper.writeValueAsBytes(Map.of(
                "schemaVersion", 1,
                "queryMode", "advanced",
                "queryFields", Map.of(),
                "columns", Map.of(),
                "order", List.of())));

        assertEquals("advanced", template.queryMode());
    }

    @Test
    void acceptsDecimalsAndDateFormat() {
        var template = policy.parse(columnsBytes(Map.of(
                "amount", Map.of("fieldType", "number", "decimals", 2),
                "createTime", Map.of("fieldType", "date", "dateFormat", "dateTime"))));

        assertEquals(2, template.columns().get("amount").decimals());
        assertEquals("dateTime", template.columns().get("createTime").dateFormat());
    }

    @Test
    void rejectsOutOfRangeDecimals() {
        for (Object invalid : List.of(-1, 7)) {
            BusinessException exception = assertThrows(BusinessException.class,
                    () -> policy.parse(columnsBytes(Map.of(
                            "amount", Map.of("fieldType", "number", "decimals", invalid)))));

            assertEquals(400, exception.getCode());
            assertEquals("页面视图模板字段或取值无效：columns.amount.decimals", exception.getMessage());
        }
    }

    @Test
    void rejectsUnknownDateFormat() {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> policy.parse(columnsBytes(Map.of(
                        "createTime", Map.of("fieldType", "date", "dateFormat", "yyyy年")))));

        assertEquals(400, exception.getCode());
        assertEquals("页面视图模板字段或取值无效：columns.createTime.dateFormat", exception.getMessage());
    }

    @Test
    void normalizesLegacyDatetimeFieldTypeOnRead() {
        String stored = """
                {"schemaVersion":1,"queryMode":"basic","queryFields":{},
                 "columns":{"createTime":{"fieldType":"datetime"}},"order":[]}
                """;

        var template = policy.read(stored);

        assertEquals("date", template.columns().get("createTime").fieldType());
        assertEquals("dateTime", template.columns().get("createTime").dateFormat());
    }

    @Test
    void keepsExplicitDateFormatWhenNormalizingLegacyDatetime() {
        String stored = """
                {"schemaVersion":1,"queryMode":"basic","queryFields":{},
                 "columns":{"createTime":{"fieldType":"datetime","dateFormat":"date"}},"order":[]}
                """;

        assertEquals("date", policy.read(stored).columns().get("createTime").dateFormat());
    }

    @Test
    void rejectsDatetimeFieldTypeOnWrite() {
        assertEquals("页面视图模板字段或取值无效：columns.c.fieldType",
                assertThrows(BusinessException.class, () -> policy.parse(columnsBytes(
                        Map.of("c", Map.of("fieldType", "datetime"))))).getMessage());
    }

    @Test
    void acceptsFormatOptions() {
        var template = policy.parse(columnsBytes(Map.of(
                "amount", Map.of(
                        "fieldType", "number",
                        "decimals", 2,
                        "numberGrouping", "comma",
                        "numberScale", 100,
                        "align", "right",
                        "prefix", "¥",
                        "suffix", "元"))));

        var column = template.columns().get("amount");
        assertEquals(2, column.decimals());
        assertEquals("comma", column.numberGrouping());
        assertEquals(100.0, column.numberScale());
        assertEquals("right", column.align());
        assertEquals("¥", column.prefix());
        assertEquals("元", column.suffix());
    }

    @Test
    void rejectsInvalidFormatEnums() {
        assertEquals("页面视图模板字段或取值无效：columns.c.numberGrouping",
                assertThrows(BusinessException.class, () -> policy.parse(columnsBytes(
                        Map.of("c", Map.of("numberGrouping", "apostrophe"))))).getMessage());
        assertEquals("页面视图模板字段或取值无效：columns.c.align",
                assertThrows(BusinessException.class, () -> policy.parse(columnsBytes(
                        Map.of("c", Map.of("align", "justify"))))).getMessage());
    }

    @Test
    void rejectsOutOfRangeNumberScale() {
        for (Object invalid : List.of(0, -1, 1_000_001)) {
            assertEquals("页面视图模板字段或取值无效：columns.c.numberScale",
                    assertThrows(BusinessException.class, () -> policy.parse(columnsBytes(
                            Map.of("c", Map.of("numberScale", invalid))))).getMessage());
        }
    }

    @Test
    void rejectsOversizedOrBlankAffix() {
        for (String invalid : List.of("", "   ", "12345678901234567")) {
            assertEquals("页面视图模板字段或取值无效：columns.c.prefix",
                    assertThrows(BusinessException.class, () -> policy.parse(columnsBytes(
                            Map.of("c", Map.of("prefix", invalid))))).getMessage());
        }
    }

    private byte[] columnsBytes(Map<String, Object> columns) {
        return mapper.writeValueAsBytes(Map.of(
                "schemaVersion", 1,
                "queryFields", Map.of(),
                "columns", columns,
                "order", List.of()));
    }

    @Test
    void rejectsUnknownQueryMode() {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> policy.parse(mapper.writeValueAsBytes(Map.of(
                        "schemaVersion", 1,
                        "queryMode", "custom",
                        "queryFields", Map.of(),
                        "columns", Map.of(),
                        "order", List.of()))));

        assertEquals(400, exception.getCode());
        assertEquals("页面视图模板字段或取值无效：queryMode", exception.getMessage());
    }
}
