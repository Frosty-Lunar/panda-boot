package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.row.Db;
import com.mybatisflex.core.row.Row;
import com.panda.system.domain.repository.TableColumnMetaRepository;
import com.panda.system.domain.vo.view.TableColumn;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 从 information_schema 读取列元数据。表名来自服务端常量，不吃前端入参。
 */
@Repository
public class TableColumnMetaRepositoryImpl implements TableColumnMetaRepository {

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

    @Override
    public List<TableColumn> listByPageKey(String pageKey) {
        String tableName = PAGE_TABLES.get(pageKey);
        if (tableName == null) {
            return List.of();
        }
        List<Row> rows = Db.selectListBySql(COLUMN_SQL, tableName);
        return rows.stream().map(row -> new TableColumn(
                row.getString("COLUMN_NAME"),
                StrUtil.nullToEmpty(row.getString("DATA_TYPE")).toLowerCase(),
                row.getInt("NUMERIC_SCALE"),
                StrUtil.nullToEmpty(row.getString("COLUMN_COMMENT")))).toList();
    }
}
