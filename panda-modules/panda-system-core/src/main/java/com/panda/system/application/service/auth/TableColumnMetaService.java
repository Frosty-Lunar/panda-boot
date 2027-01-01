package com.panda.system.application.service.auth;

import com.panda.system.domain.repository.TableColumnMetaRepository;
import com.panda.system.domain.vo.view.TableColumn;
import com.panda.system.domain.vo.view.TableColumnMeta;
import com.panda.system.domain.vo.view.ViewColumnFieldType;
import com.panda.system.domain.vo.view.ViewDateFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * 把库表列类型翻译成页面视图可用的默认字段类型。
 *
 * <p>pageKey 在这里映射到具体表，前端只能拿到自己页面这一张表的列结构。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TableColumnMetaService {

    private final TableColumnMetaRepository tableColumnMetaRepository;

    /** 日期时间的驱动类型名，大小写按 MySQL 上报的小写处理。 */
    private static final Set<String> DATE_TIME_TYPES = Set.of("datetime", "timestamp");
    private static final Set<String> DATE_TYPES = Set.of("date");
    private static final Set<String> TIME_TYPES = Set.of("time");
    private static final Set<String> NUMBER_TYPES = Set.of(
            "tinyint", "smallint", "mediumint", "int", "integer", "bigint", "bit",
            "decimal", "numeric", "double", "float", "real", "year");

    public List<TableColumnMeta> listByPageKey(String pageKey) {
        try {
            return tableColumnMetaRepository.listByPageKey(pageKey).stream().map(this::toMeta).toList();
        } catch (RuntimeException exception) {
            // 元数据只是设置面板的辅助提示，取不到不应影响页面本身可用。
            log.warn("读取表结构失败，字段类型提示将为空: pageKey={}", pageKey, exception);
            return List.of();
        }
    }

    private TableColumnMeta toMeta(TableColumn column) {
        return new TableColumnMeta(
                column.columnName(),
                column.dataType(),
                column.numericScale(),
                column.columnComment(),
                suggestedFieldType(column.dataType()),
                suggestedDateFormat(column.dataType()));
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
