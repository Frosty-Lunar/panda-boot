package com.panda.framework.query;

import com.mybatisflex.core.query.CPI;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryMethods;
import com.mybatisflex.core.query.QueryOrderBy;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.exception.BusinessException;
import com.panda.common.query.AdvancedQuery;
import com.panda.common.query.AdvancedQueryCondition;
import com.panda.common.query.AdvancedQueryGroup;
import com.panda.common.query.AdvancedQuerySort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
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
    private static final int MAX_DEPTH = 4;
    private static final int MAX_TOTAL_GROUPS = 16;
    private static final int MAX_TOTAL_CONDITIONS = 32;
    private static final int MAX_LIST_VALUES = 20;
    private static final int MAX_SORT_FIELDS = 4;
    private static final int MAX_NUMERIC_LENGTH = 20;
    private static final Set<String> COMMON_OPERATORS =
            Set.of("eq", "ne", "in", "notIn", "isNull", "isNotNull");
    private static final Set<String> TEXT_OPERATORS =
            Set.of("contains", "notContains", "startsWith", "endsWith", "isEmpty", "isNotEmpty");
    private static final Set<String> ORDERED_OPERATORS =
            Set.of("gt", "ge", "lt", "le", "between", "notBetween");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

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
        if (advancedQuery == null) {
            return wrapper;
        }
        String match = advancedQuery.match();
        if (match != null && !validMatch(match)) {
            throw invalid("高级查询组合方式无效");
        }
        List<AdvancedQueryGroup> groups = advancedQuery.groups();
        QueryCondition root = groups == null || groups.isEmpty() ? null
                : addGroups(null, groups, "any".equals(match), fields, new Budget(), 1);
        applySorting(wrapper, advancedQuery.sorting(), fields);
        return root == null ? wrapper : wrapper.and(root);
    }

    private static void applySorting(QueryWrapper wrapper, List<AdvancedQuerySort> sorting,
                                     Map<String, FieldSpec> fields) {
        if (sorting == null || sorting.isEmpty()) {
            return;
        }
        if (sorting.size() > MAX_SORT_FIELDS) {
            throw invalid("高级查询排序字段过多");
        }
        List<QueryOrderBy> defaults = CPI.getOrderBys(wrapper);
        List<QueryOrderBy> orders = new ArrayList<>(sorting.size() + (defaults == null ? 0 : defaults.size()));
        Set<QueryColumn> columns = new HashSet<>();
        for (AdvancedQuerySort item : sorting) {
            FieldSpec spec = item == null || item.field() == null ? null : fields.get(item.field());
            if (spec == null || !("asc".equals(item.order()) || "desc".equals(item.order()))
                    || !columns.add(spec.column())) {
                throw invalid("高级查询排序无效");
            }
            orders.add("asc".equals(item.order()) ? spec.column().asc() : spec.column().desc());
        }
        if (defaults != null) {
            for (QueryOrderBy fallback : defaults) {
                if (!columns.contains(fallback.getQueryColumn())) {
                    orders.add(fallback);
                }
            }
        }
        CPI.setOrderBys(wrapper, orders);
    }

    private static QueryCondition addGroups(QueryCondition expression, List<AdvancedQueryGroup> groups,
                                            boolean any, Map<String, FieldSpec> fields, Budget budget, int depth) {
        if (groups == null || groups.isEmpty()) {
            return expression;
        }
        if (groups.size() > MAX_GROUPS) {
            throw invalid("高级查询条件最多 " + MAX_GROUPS + " 组");
        }
        if (depth > MAX_DEPTH) {
            throw invalid("高级查询条件最多嵌套 " + MAX_DEPTH + " 层");
        }
        for (AdvancedQueryGroup group : groups) {
            if (++budget.groups > MAX_TOTAL_GROUPS) {
                throw invalid("高级查询条件总组数过多");
            }
            expression = combine(expression, buildGroup(group, fields, budget, depth), any);
        }
        return expression;
    }

    private static QueryCondition buildGroup(AdvancedQueryGroup group, Map<String, FieldSpec> fields,
                                             Budget budget, int depth) {
        if (group == null || !validMatch(group.match())) {
            throw invalid("高级查询条件组无效");
        }
        List<AdvancedQueryCondition> conditions = group.conditions();
        boolean any = "any".equals(group.match());
        QueryCondition expression = null;
        if (conditions != null) {
            if (conditions.size() > MAX_CONDITIONS) {
                throw invalid("高级查询条件组无效");
            }
            budget.conditions += conditions.size();
            if (budget.conditions > MAX_TOTAL_CONDITIONS) {
                throw invalid("高级查询条件总数过多");
            }
            for (AdvancedQueryCondition condition : conditions) {
                expression = combine(expression, build(condition, fields), any);
            }
        }
        expression = addGroups(expression, group.groups(), any, fields, budget, depth + 1);
        if (expression == null) {
            throw invalid("高级查询条件组无效");
        }
        return expression;
    }

    private static QueryCondition combine(QueryCondition expression, QueryCondition next, boolean any) {
        // Flex adds conditions inside the receiver's bracket; make a distinct parent for siblings.
        return expression == null ? QueryMethods.bracket(next) : any ? expression.or(next) : expression.and(next);
    }

    private static boolean validMatch(String match) {
        return "all".equals(match) || "any".equals(match);
    }

    private static final class Budget {
        private int groups;
        private int conditions;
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
        if (operator == null || !(COMMON_OPERATORS.contains(operator) || operators.contains(operator))) {
            throw invalid("不支持的运算符");
        }
        QueryColumn column = spec.column();
        return switch (operator) {
            case "isNull" -> column.isNull();
            case "isNotNull" -> column.isNotNull();
            case "isEmpty" -> column.eq("", true);
            case "isNotEmpty" -> column.ne("", true);
            case "in", "notIn" -> {
                Object[] values = parseList(spec.type(), condition.values());
                yield "in".equals(operator) ? column.in(values) : column.notIn(values);
            }
            case "between", "notBetween" -> {
                String valueTo = trim(condition.valueTo());
                if (valueTo.isEmpty()) {
                    throw invalid("范围查询必须填写结束值");
                }
                Object start = parse(spec.type(), trim(condition.value()));
                Object end = parse(spec.type(), valueTo);
                yield "between".equals(operator) ? column.between(start, end) : column.notBetween(start, end);
            }
            default -> compare(column, operator, parse(spec.type(), trim(condition.value())));
        };
    }

    private static QueryCondition compare(QueryColumn column, String operator, Object value) {
        return switch (operator) {
            case "eq" -> column.eq(value);
            case "ne" -> column.ne(value);
            case "contains" -> column.like(value);
            case "notContains" -> column.notLike(value);
            case "startsWith" -> column.likeLeft(value);
            case "endsWith" -> column.likeRight(value);
            case "gt" -> column.gt(value);
            case "ge" -> column.ge(value);
            case "lt" -> column.lt(value);
            case "le" -> column.le(value);
            default -> throw invalid("不支持的运算符");
        };
    }

    private static Object[] parseList(FieldType type, List<String> values) {
        if (values == null || values.isEmpty() || values.size() > MAX_LIST_VALUES) {
            throw invalid("列表查询必须填写 1 至 " + MAX_LIST_VALUES + " 个值");
        }
        Object[] parsed = new Object[values.size()];
        int index = 0;
        for (String value : values) {
            parsed[index++] = parse(type, trim(value));
        }
        return parsed;
    }

    private static Object parse(FieldType type, String value) {
        if (value.isEmpty()) {
            throw invalid("高级查询值不能为空");
        }
        if (value.length() > MAX_TEXT_LENGTH) {
            throw invalid("高级查询值过长");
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
