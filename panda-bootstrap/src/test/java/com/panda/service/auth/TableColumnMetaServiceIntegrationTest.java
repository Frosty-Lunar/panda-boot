package com.panda.service.auth;

import com.panda.system.domain.vo.view.TableColumnMeta;
import com.panda.system.application.service.auth.TableColumnMetaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 列元数据要真的从 information_schema 读出并推断出默认类型，
 * 用真实库验证 SQL、别名映射与类型判断三者一致。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class TableColumnMetaServiceIntegrationTest {

    @Autowired
    private TableColumnMetaService service;

    @Test
    void readsRoleTableColumnsWithSuggestedTypes() {
        List<TableColumnMeta> columns = service.listByPageKey("system-role");

        assertTrue(columns.size() > 5, "应读出 system_role 的全部列");

        TableColumnMeta sort = column(columns, "sort");
        assertEquals("number", sort.suggestedFieldType());

        TableColumnMeta createTime = column(columns, "create_time");
        // 日期与日期时间合并为一种字段类型，精度由 suggestedDateFormat 表达
        assertEquals("date", createTime.suggestedFieldType());
        assertEquals("dateTime", createTime.suggestedDateFormat());

        TableColumnMeta name = column(columns, "name");
        assertEquals("text", name.suggestedFieldType());
        assertEquals(null, name.suggestedDateFormat());
    }

    @Test
    void returnsEmptyForUnknownPageKey() {
        assertEquals(List.of(), service.listByPageKey("system-not-registered"));
    }

    private TableColumnMeta column(List<TableColumnMeta> columns, String name) {
        return columns.stream()
                .filter(item -> name.equals(item.columnName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少列：" + name));
    }
}
