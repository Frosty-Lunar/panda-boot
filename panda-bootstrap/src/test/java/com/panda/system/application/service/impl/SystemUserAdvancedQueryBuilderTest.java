package com.panda.system.application.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.exception.BusinessException;
import com.panda.common.query.AdvancedQuery;
import com.panda.common.query.AdvancedQueryCondition;
import com.panda.common.query.AdvancedQueryGroup;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemUserAdvancedQueryBuilderTest {
    private final SystemUserAdvancedQueryBuilder builder = new SystemUserAdvancedQueryBuilder();

    @Test
    void combinesGroupsAndSupportsAnyWithinEachGroup() {
        QueryWrapper wrapper = builder.apply(QueryWrapper.create(), query(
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
        QueryWrapper wrapper = builder.apply(QueryWrapper.create(), query(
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
                () -> builder.apply(QueryWrapper.create(), query));
        assertEquals(400, exception.getCode());
        assertEquals("高级查询条件最多 4 组", exception.getMessage());
    }

    @Test
    void noAdvancedGroupsLeavesBaseQueryUsable() {
        QueryWrapper wrapper = builder.apply(
                QueryWrapper.create().where("username like 'base%'"),
                new AdvancedQuery(List.of()));
        assertTrue(normalize(wrapper.toSQL()).contains("username like 'base%'"));
        assertFalse(normalize(wrapper.toSQL()).contains("advanced"));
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
                () -> builder.apply(QueryWrapper.create(), query(group)));
        assertEquals(400, exception.getCode());
        assertEquals(message, exception.getMessage());
    }

    private String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").toLowerCase();
    }
}
