package com.panda.framework.query;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryMethods;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.exception.BusinessException;
import com.panda.common.query.AdvancedQuery;
import com.panda.common.query.AdvancedQueryCondition;
import com.panda.common.query.AdvancedQueryGroup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把前端提交的高级查询条件转换成受控的 MyBatis-Flex 条件。
 *
 * 字段、运算符、类型全部来自调用方声明的白名单，任何不在白名单里的字段
 * 都会直接报错，避免把用户输入拼进 SQL。
 */
public final class AdvancedQueryBuilder {
    public static final int MAX_GROUPS = 4;
    public static final int MAX_CONDITIONS = 8;
    public static final int MAX_TEXT_LENGTH = 100;
    private static final int MAX_NUMERIC_LENGTH = 20;
    private static final Set<String> MATCH_MODES = Set.of("all", "any");
    private static final Set<String> TEXT_OPERATORS =
            Set.of("eq", "ne", "contains", "startsWith", "endsWith");
    private static final Set<String> ORDERED_OPERATORS =
            Set.of("eq", "ne", "gt", "ge", "lt", "le", "between");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private AdvancedQueryBuilder() {
    }

    /** 字段类型决定可用的运算符和值解析方式 */
    public enum FieldType {
        TEXT,
        NUMBER,
        DATETIME
    }

    /** 白名单中的一个字段 */
    public record FieldSpec(QueryColumn column, FieldType type) {
    }

    /**
     * 把高级查询条件追加到已有查询上。
     *
     * @param wrapper       已有基础条件
     * @param advancedQuery 前端提交的条件，null 或空组时原样返回
     * @param fields        该业务模块允许查询的字段白名单
     */
    public static QueryWrapper apply(QueryWrapper wrapper,
                                     AdvancedQuery advancedQuery,
                                     Map<String, FieldSpec> fields) {
        List<AdvancedQueryGroup> groups = advancedQuery == null ? null : advancedQuery.groups();
        if (groups == null || groups.isEmpty()) {
            return wrapper;
        }
        if (groups.size() > MAX_GROUPS) {
            throw invalid("高级查询条件最多 " + MAX_GROUPS + " 组");
        }

        QueryCondition outer = null;
        for (AdvancedQueryGroup group : groups) {
            if (group == null || !MATCH_MODES.contains(group.match())
                    || group.conditions() == null || group.conditions().isEmpty()
                    || group.conditions().size() > MAX_CONDITIONS) {
                throw invalid("高级查询条件组无效");
            }

            QueryCondition inner = null;
            for (AdvancedQueryCondition condition : group.conditions()) {
                QueryCondition next = build(condition, fields);
                if (inner == null) {
                    inner = next;
                } else if ("any".equals(group.match())) {
                    inner = inner.or(next);
                } else {
                    inner = inner.and(next);
                }
            }
            QueryCondition bracket = QueryMethods.bracket(inner);
            outer = outer == null ? bracket : outer.and(bracket);
        }
        return wrapper.where(outer);
    }

    private static QueryCondition build(AdvancedQueryCondition condition,
                                        Map<String, FieldSpec> fields) {
        if (condition == null || condition.field() == null) {
            throw invalid("高级查询字段不能为空");
        }
        FieldSpec spec = fields.get(condition.field());
        if (spec == null) {
            throw invalid("不支持的高级查询字段");
        }
        String operator = condition.operator();
        Set<String> operators = spec.type() == FieldType.TEXT ? TEXT_OPERATORS : ORDERED_OPERATORS;
        if (operator == null || !operators.contains(operator)) {
            throw invalid("不支持的运算符");
        }
        String value = trim(condition.value());
        String valueTo = trim(condition.valueTo());
        if ("between".equals(operator) && valueTo.isEmpty()) {
            throw invalid("范围查询必须填写结束值");
        }
        if (value.isEmpty()) {
            throw invalid("高级查询值不能为空");
        }
        if (value.length() > MAX_TEXT_LENGTH || valueTo.length() > MAX_TEXT_LENGTH) {
            throw invalid("高级查询值过长");
        }

        Object parsed = parse(spec.type(), value);
        Object parsedTo = "between".equals(operator) ? parse(spec.type(), valueTo) : null;

        return switch (operator) {
            case "eq" -> spec.column().eq(parsed);
            case "ne" -> spec.column().ne(parsed);
            case "contains" -> spec.column().like(value);
            case "startsWith" -> spec.column().likeLeft(value);
            case "endsWith" -> spec.column().likeRight(value);
            case "gt" -> spec.column().gt(parsed);
            case "ge" -> spec.column().ge(parsed);
            case "lt" -> spec.column().lt(parsed);
            case "le" -> spec.column().le(parsed);
            case "between" -> spec.column().between(parsed, parsedTo);
            default -> throw invalid("不支持的运算符");
        };
    }

    private static Object parse(FieldType type, String value) {
        if (value.isEmpty()) {
            throw invalid("高级查询值不能为空");
        }
        try {
            return switch (type) {
                case TEXT -> value;
                case NUMBER -> {
                    if (value.length() > MAX_NUMERIC_LENGTH) {
                        throw invalid("数字查询值过长");
                    }
                    yield new BigDecimal(value);
                }
                case DATETIME -> value.length() == 10
                        ? LocalDate.parse(value, DATE_FORMAT).atStartOfDay()
                        : LocalDateTime.parse(value, DATE_TIME_FORMAT);
            };
        } catch (DateTimeParseException | NumberFormatException exception) {
            throw invalid(type == FieldType.NUMBER ? "数字查询值格式无效" : "时间查询格式无效");
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(400, message);
    }
}
