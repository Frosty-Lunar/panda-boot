package com.panda.system.application.service.monitor.impl;

import com.panda.common.exception.BusinessException;
import com.panda.common.query.AdvancedQuery;
import com.panda.common.query.AdvancedQueryCondition;
import com.panda.common.query.AdvancedQueryGroup;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserVO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

record OnlineSessionFilter(Predicate<OnlineUserVO> matches, Comparator<OnlineUserVO> order) {
    private static final Map<String, Function<OnlineUserVO, String>> FIELDS = Map.of(
            "username", OnlineUserVO::getUsername, "realName", OnlineUserVO::getRealName,
            "loginIp", OnlineUserVO::getLoginIp, "loginLocation", OnlineUserVO::getLoginLocation,
            "browser", OnlineUserVO::getBrowser, "os", OnlineUserVO::getOs);

    static OnlineSessionFilter compile(AdvancedQuery query) {
        var limits = new int[2];
        var rules = groups(query.groups(), 1, limits);
        var order = Comparator.comparing(OnlineUserVO::getLoginTime).reversed()
                .thenComparing(OnlineUserVO::getSessionId);
        if (query.sorting() != null && !query.sorting().isEmpty()) {
            if (query.sorting().size() > 4) throw invalid();
            var seen = new HashSet<String>();
            Comparator<OnlineUserVO> requested = null;
            for (var sort : query.sorting()) {
                var field = FIELDS.get(sort.field());
                if (field == null || !seen.add(sort.field())) throw invalid();
                Comparator<String> values = switch (sort.order()) {
                    case "asc" -> Comparator.naturalOrder();
                    case "desc" -> Comparator.reverseOrder();
                    default -> throw invalid();
                };
                Comparator<OnlineUserVO> next = Comparator.comparing(field, Comparator.nullsLast(values));
                requested = requested == null ? next : requested.thenComparing(next);
            }
            order = requested.thenComparing(order);
        }
        return new OnlineSessionFilter(rules.isEmpty() ? row -> true : combine(query.match(), rules), order);
    }

    private static List<Predicate<OnlineUserVO>> groups(List<AdvancedQueryGroup> groups, int depth, int[] limits) {
        if (groups == null || groups.isEmpty()) return List.of();
        if (depth > 4 || groups.size() > 4 || (limits[0] += groups.size()) > 16) throw invalid();
        var result = new ArrayList<Predicate<OnlineUserVO>>(groups.size());
        for (var group : groups) {
            var nodes = new ArrayList<>(groups(group.groups(), depth + 1, limits));
            if (group.conditions() != null) {
                if (group.conditions().size() > 8 || (limits[1] += group.conditions().size()) > 32) throw invalid();
                for (var rule : group.conditions()) nodes.add(condition(rule));
            }
            if (nodes.isEmpty()) throw invalid();
            result.add(combine(group.match(), nodes));
        }
        return result;
    }

    private static Predicate<OnlineUserVO> combine(String match, List<Predicate<OnlineUserVO>> nodes) {
        if (match != null && !"all".equals(match) && !"any".equals(match)) throw invalid();
        if ("any".equals(match)) return row -> {
            for (var node : nodes) if (node.test(row)) return true;
            return false;
        };
        return row -> {
            for (var node : nodes) if (!node.test(row)) return false;
            return true;
        };
    }

    private static Predicate<OnlineUserVO> condition(AdvancedQueryCondition rule) {
        var field = FIELDS.get(rule.field());
        if (field == null || rule.operator() == null) throw invalid();
        String operator = rule.operator();
        Predicate<String> test = switch (operator) {
            case "isNull" -> value -> value == null;
            case "isNotNull" -> value -> value != null;
            case "isEmpty" -> ""::equals;
            case "isNotEmpty" -> value -> value != null && !value.isEmpty();
            case "in", "notIn" -> {
                if (rule.values() == null || rule.values().isEmpty() || rule.values().size() > 20) throw invalid();
                var expected = new HashSet<String>();
                for (String entry : rule.values()) expected.add(requireText(entry));
                yield value -> value != null && (expected.contains(value) == "in".equals(operator));
            }
            case "eq", "ne", "contains", "notContains", "startsWith", "endsWith" -> {
                String expected = requireText(rule.value());
                yield switch (operator) {
                    case "eq" -> expected::equals;
                    case "ne" -> value -> value != null && !expected.equals(value);
                    case "contains" -> value -> value != null && value.contains(expected);
                    case "notContains" -> value -> value != null && !value.contains(expected);
                    case "startsWith" -> value -> value != null && value.startsWith(expected);
                    default -> value -> value != null && value.endsWith(expected);
                };
            }
            default -> throw invalid();
        };
        return row -> test.test(field.apply(row));
    }

    private static String requireText(String value) {
        if (value == null || value.isBlank()) throw invalid();
        return value.trim();
    }

    private static BusinessException invalid() {
        return new BusinessException(400, "在线会话筛选条件不正确");
    }
}
