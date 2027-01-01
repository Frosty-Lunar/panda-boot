package com.panda.framework.query;

import com.mybatisflex.core.query.CPI;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.exception.BusinessException;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.common.query.AdvancedQuery;
import com.panda.common.query.AdvancedQueryCondition;
import com.panda.common.query.AdvancedQueryConverter;
import com.panda.common.query.AdvancedQueryGroup;
import com.panda.common.query.AdvancedQuerySort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 用用户表的字段白名单驱动 AdvancedQueryBuilder，覆盖条件、排序与各类非法输入。 */
class AdvancedQueryBuilderTest {

    private static final Map<String, FieldSpec> FIELDS = Map.of(
            "username", new FieldSpec(new QueryColumn("username"), FieldType.TEXT),
            "mobile", new FieldSpec(new QueryColumn("mobile"), FieldType.TEXT),
            "email", new FieldSpec(new QueryColumn("email"), FieldType.TEXT),
            "status", new FieldSpec(new QueryColumn("status"), FieldType.NUMBER),
            "createTime", new FieldSpec(new QueryColumn("create_time"), FieldType.DATETIME),
            "loginTime", new FieldSpec(new QueryColumn("login_time"), FieldType.DATETIME));

    private QueryWrapper apply(QueryWrapper wrapper, AdvancedQuery query) {
        return AdvancedQueryBuilder.apply(wrapper, query, FIELDS);
    }

    @Test
    void combinesGroupsAndSupportsAnyWithinEachGroup() {
        QueryWrapper wrapper = apply(QueryWrapper.create(), query(
                group("all",
                        condition("username", "contains", "alice", null),
                        condition("mobile", "startsWith", "138", null)),
                group("any",
                        condition("status", "eq", "0", null),
                        condition("createTime", "between",
                                "2026-12-01", "2026-12-31 23:59:59"))
        ));

        String sql = normalize(wrapper.toSQL());
        assertTrue(sql.contains("`username` like '%alice%'"), sql);
        assertTrue(sql.contains("`mobile` like '138%'"), sql);
        assertTrue(sql.contains("`status` = 0"), sql);
        assertTrue(sql.contains("`create_time` between"), sql);
        assertTrue(sql.contains(" and "), sql);
        assertTrue(sql.contains(" or "), sql);
    }

    @Test
    void acceptsDateOnlyAsStartOfDayAndNumericOperators() {
        QueryWrapper wrapper = apply(QueryWrapper.create(), query(
                group("all",
                        condition("status", "ge", "1", null),
                        condition("loginTime", "ge", "2026-12-01", null))
        ));

        String sql = normalize(wrapper.toSQL());
        assertTrue(sql.contains("`status` >= 1"), sql);
        assertTrue(sql.contains("`login_time` >="), sql);
    }

    @Test
    void rejectsUnknownFieldOperatorAndValues() {
        assertInvalid("不支持的高级查询字段",
                group("all", condition("password", "eq", "x", null)));
        assertInvalid("不支持的运算符",
                group("all", condition("username", "gt", "alice", null)));
        assertInvalid("高级查询值不能为空",
                group("all", condition("username", "contains", " ", null)));
        assertInvalid("范围查询必须填写结束值",
                group("all", condition("createTime", "between", "2026-12-01", null)));
        assertInvalid("时间查询格式无效",
                group("all", condition("createTime", "gt", "not-a-date", null)));
        assertInvalid("数字查询值格式无效",
                group("all", condition("status", "gt", "abc", null)));
    }

    @Test
    void rejectsTooManyGroupsOrConditions() {
        List<AdvancedQueryCondition> nineConditions = new ArrayList<>();
        for (int index = 0; index < 9; index++) {
            nineConditions.add(condition("username", "contains", "alice", null));
        }
        assertInvalid("高级查询条件组无效",
                new AdvancedQueryGroup("all", nineConditions));
    }

    @Test
    void rejectsTooManyGroups() {
        AdvancedQueryGroup valid = group("all", condition("username", "contains", "a", null));
        AdvancedQuery query = query(valid, valid, valid, valid, valid);
        BusinessException exception = assertThrows(BusinessException.class,
                () -> apply(QueryWrapper.create(), query));
        assertEquals(400, exception.getCode());
        assertEquals("高级查询条件最多 4 组", exception.getMessage());
    }

    @Test
    void noAdvancedGroupsLeavesBaseQueryUsable() {
        QueryWrapper wrapper = apply(
                QueryWrapper.create().where("username like 'base%'"),
                new AdvancedQuery(List.of()));
        assertTrue(normalize(wrapper.toSQL()).contains("username like 'base%'"));
        assertFalse(normalize(wrapper.toSQL()).contains("advanced"));
    }

    @Test
    void keepsRootAnyInsideFixedScopeAndBindsNestedListAndRangeValues() {
        AdvancedQuery query = new AdvancedQueryConverter().convert("""
                {"match":"any","groups":[
                  {"match":"all","conditions":[{"field":"username","operator":"notContains","value":"o'neil"}],
                   "groups":[{"match":"any","conditions":[
                     {"field":"status","operator":"in","values":["1","2"]},
                     {"field":"mobile","operator":"isEmpty"}]}]},
                  {"match":"all","conditions":[{"field":"createTime","operator":"notBetween",
                                                 "value":"2026-12-01","valueTo":"2026-12-31"}]}
                ]}
                """);
        QueryWrapper wrapper = apply(QueryWrapper.create().where(new QueryColumn("tenant_id").eq(7)), query);
        String sql = normalize(wrapper.toSQL());
        assertTrue(sql.contains("`tenant_id` = 7 and ((`username` not like"), sql);
        assertTrue(sql.contains("and (`status` in"), sql);
        assertTrue(sql.contains("or `mobile` = '')) or (`create_time` not between"), sql);
        assertArrayEquals(new Object[]{7, "%o'neil%", BigDecimal.ONE, new BigDecimal("2"), "",
                LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 0, 0)},
                CPI.getConditionValueArray(wrapper));
    }

    @Test
    void groupsWithOnlyChildrenKeepTheirOwnMatchMode() {
        AdvancedQueryGroup left = group("any",
                condition("username", "eq", "alice", null), condition("username", "eq", "bob", null));
        AdvancedQueryGroup right = group("any",
                condition("status", "eq", "1", null), condition("status", "eq", "2", null));
        AdvancedQuery query = new AdvancedQuery(List.of(
                new AdvancedQueryGroup("all", null, List.of(left, right)),
                group("all", condition("email", "isNull", null, null))), "any");
        String sql = normalize(apply(QueryWrapper.create(), query).toSQL());
        assertTrue(sql.contains("((`username` = 'alice' or `username` = 'bob') and "
                + "(`status` = 1 or `status` = 2)) or (`email` is null)"), sql);
    }

    @Test
    void supportsNegativeListAndDistinctNullAndEmptyChecks() {
        QueryWrapper wrapper = apply(QueryWrapper.create(), query(group("all",
                new AdvancedQueryCondition("username", "notIn", null, null, List.of("alice", "bob")),
                condition("mobile", "isNull", null, null),
                condition("email", "isNotEmpty", null, null),
                condition("loginTime", "isNotNull", null, null))));
        String sql = normalize(wrapper.toSQL());
        assertTrue(sql.contains("`username` not in"), sql);
        assertTrue(sql.contains("`mobile` is null"), sql);
        assertTrue(sql.contains("`email` != ''") || sql.contains("`email` <> ''"), sql);
        assertTrue(sql.contains("`login_time` is not null"), sql);
    }

    @Test
    void rejectsDeepGroupsAndInvalidListValues() {
        AdvancedQueryGroup nested = group("all", condition("username", "eq", "a", null));
        for (int index = 0; index < 4; index++) {
            nested = new AdvancedQueryGroup("all", null, List.of(nested));
        }
        assertInvalid("高级查询条件最多嵌套 4 层", nested);
        assertInvalid("列表查询必须填写 1 至 20 个值",
                group("all", new AdvancedQueryCondition("status", "in", null, null, List.of())));
        assertInvalid("数字查询值格式无效",
                group("all", new AdvancedQueryCondition("status", "notIn", null, null, List.of("1", "a"))));
        assertInvalid("不支持的运算符", group("all", condition("status", "isEmpty", null, null)));
        assertThrows(IllegalArgumentException.class, () -> new AdvancedQueryConverter().convert("{bad json}"));
    }

    @Test
    void appliesSortOnlyBeforeDefaultOrderAndRejectsUnknownSortFields() {
        QueryWrapper wrapper = QueryWrapper.create().orderBy(new QueryColumn("id").desc());
        apply(wrapper, new AdvancedQuery(List.of(), null,
                List.of(new AdvancedQuerySort("status", "asc"), new AdvancedQuerySort("username", "desc"))));
        String sql = normalize(wrapper.toSQL());
        assertTrue(sql.contains("order by `status` asc, `username` desc, `id` desc"), sql);
        assertThrows(BusinessException.class, () -> apply(QueryWrapper.create(),
                new AdvancedQuery(List.of(), null, List.of(new AdvancedQuerySort("password", "asc")))));
    }

    private AdvancedQuery query(AdvancedQueryGroup... groups) {
        return new AdvancedQuery(List.of(groups));
    }

    private AdvancedQueryGroup group(String match, AdvancedQueryCondition... conditions) {
        return new AdvancedQueryGroup(match, List.of(conditions));
    }

    private AdvancedQueryCondition condition(
            String field, String operator, String value, String valueTo) {
        return new AdvancedQueryCondition(field, operator, value, valueTo);
    }

    private void assertInvalid(String message, AdvancedQueryGroup group) {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> apply(QueryWrapper.create(), query(group)));
        assertEquals(400, exception.getCode());
        assertEquals(message, exception.getMessage());
    }

    private String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").replace(" )", ")").toLowerCase();
    }
}
