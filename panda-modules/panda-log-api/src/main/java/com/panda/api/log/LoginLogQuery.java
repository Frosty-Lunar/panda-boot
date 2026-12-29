package com.panda.api.log;

import com.panda.common.query.AdvancedQuery;

import java.time.LocalDateTime;

public record LoginLogQuery(
        int pageNo, int pageSize, String username, String realName, String loginIp,
        Integer loginStatus, Integer loginType,
        LocalDateTime loginStartTime, LocalDateTime loginEndTime, Long userId,
        AdvancedQuery advancedQuery) {
    public LoginLogQuery {
        if (pageNo < 1 || pageSize < 1) {
            throw new IllegalArgumentException("Page number and size must be positive");
        }
    }

    /** 不传高级查询时的常用构造：保持原有调用点不变 */
    public LoginLogQuery(int pageNo, int pageSize, String username, String realName, String loginIp,
                         Integer loginStatus, Integer loginType,
                         LocalDateTime loginStartTime, LocalDateTime loginEndTime, Long userId) {
        this(pageNo, pageSize, username, realName, loginIp, loginStatus, loginType,
                loginStartTime, loginEndTime, userId, null);
    }
}
