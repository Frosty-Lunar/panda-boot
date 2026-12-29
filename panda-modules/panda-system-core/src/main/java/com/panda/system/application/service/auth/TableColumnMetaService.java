package com.panda.system.application.service.auth;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.row.Db;
import com.mybatisflex.core.row.Row;
import com.panda.system.domain.vo.view.TableColumnMeta;
import com.panda.system.domain.vo.view.ViewColumnFieldType;
import com.panda.system.domain.vo.view.ViewDateFormat;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把库表列类型翻译成页面视图可用的默认字段类型。
 *
 * <p>pageKey 在这里映射到具体表，前端只能拿到自己页面这一张表的列结构；
 * 未登记的 pageKey 直接返回空列表，不做任何查询。SQL 用 MyBatis-Flex 的
 * {@link Db} 直接执行，表名来自服务端常量，不吃前端入参。</p>
 */
@Slf4j
@Service
public class TableColumnMetaService {
    /** 页面标识 → 物理表名。视图模板的 pageKey 与前端页面一一对应。 */
    private static final Map<String, String> PAGE_TABLES = Map.ofEntries(
            Map.entry("system-user", "system_users"),
            Map.entry("system-role", "system_role"),
            Map.entry("system-menu", "system_menu"),
            Map.entry("system-dict-type", "system_dict_type"),
            Map.entry("system-dict-item", "system_dict_item"),
            Map.entry("system-config", "system_config"),
            Map.entry("system-job", "system_job"),
            Map.entry("system-notification", "system_notification"),
            Map.entry("system-oss-config", "system_oss_config"),
            Map.entry("monitor-api-log", "system_api_log"),
            Map.entry("monitor-login-log", "system_login_log"),
            Map.entry("monitor-job-log", "system_job_log"),
            Map.entry("monitor-online-user", "system_users"));

    private static final String COLUMN_SQL = """
            SELECT COLUMN_NAME, DATA_TYPE, NUMERIC_SCALE, COLUMN_COMMENT
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?
            ORDER BY ORDINAL_POSITION
            """;

    /** 日期时间的驱动类型名，大小写按 MySQL 上报的小写处理。 */
    private static final Set<String> DATE_TIME_TYPES = Set.of("datetime", "timestamp");
    private static final Set<String> DATE_TYPES = Set.of("date");
    private static final Set<String> TIME_TYPES = Set.of("time");
    private static final Set<String> NUMBER_TYPES = Set.of(
            "tinyint", "smallint", "mediumint", "int", "integer", "bigint", "bit",
            "decimal", "numeric", "double", "float", "real", "year");

    public List<TableColumnMeta> listByPageKey(String pageKey) {
        String tableName = PAGE_TABLES.get(pageKey);
        if (tableName == null) {
            return List.of();
        }
        try {
            List<Row> rows = Db.selectListBySql(COLUMN_SQL, tableName);
            return rows.stream().map(this::toMeta).toList();
        } catch (RuntimeException exception) {
            // 元数据只是设置面板的辅助提示，取不到不应影响页面本身可用。
            log.warn("读取表结构失败，字段类型提示将为空: pageKey={}, table={}", pageKey, tableName, exception);
            return List.of();
        }
    }

    private TableColumnMeta toMeta(Row row) {
        String dataType = StrUtil.nullToEmpty(row.getString("DATA_TYPE")).toLowerCase();
        return new TableColumnMeta(
                row.getString("COLUMN_NAME"),
                dataType,
                row.getInt("NUMERIC_SCALE"),
                StrUtil.nullToEmpty(row.getString("COLUMN_COMMENT")),
                suggestedFieldType(dataType),
                suggestedDateFormat(dataType));
    }

    /**
     * 只推断物理类型能确定的字段类型；字典与状态无法从列类型判断，
     * 必须由页面声明，这里不猜，统一回落到文本。
     */
    private String suggestedFieldType(String dataType) {
        if (DATE_TIME_TYPES.contains(dataType) || DATE_TYPES.contains(dataType) || TIME_TYPES.contains(dataType)) {
            // 日期与日期时间合并为一种字段类型，时间精度交给 dateFormat
            return ViewColumnFieldType.DATE.code();
        }
        if (NUMBER_TYPES.contains(dataType)) {
            return ViewColumnFieldType.NUMBER.code();
        }
        return ViewColumnFieldType.TEXT.code();
    }

    private String suggestedDateFormat(String dataType) {
        if (DATE_TIME_TYPES.contains(dataType)) {
            return ViewDateFormat.DATE_TIME.code();
        }
        if (DATE_TYPES.contains(dataType)) {
            return ViewDateFormat.DATE.code();
        }
        if (TIME_TYPES.contains(dataType)) {
            return ViewDateFormat.TIME.code();
        }
        return null;
    }
}
