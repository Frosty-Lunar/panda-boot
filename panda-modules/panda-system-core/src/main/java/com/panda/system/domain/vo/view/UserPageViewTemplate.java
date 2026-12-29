package com.panda.system.domain.vo.view;

import java.util.List;
import java.util.Map;

/**
 * 与当前账号绑定的页面视图模板。
 */
public record UserPageViewTemplate(
        int schemaVersion,
        String queryMode,
        Map<String, Boolean> queryFields,
        Map<String, UserPageViewColumn> columns,
        List<String> order) {
    public static UserPageViewTemplate empty() {
        return new UserPageViewTemplate(1, "basic", Map.of(), Map.of(), List.of());
    }
}
