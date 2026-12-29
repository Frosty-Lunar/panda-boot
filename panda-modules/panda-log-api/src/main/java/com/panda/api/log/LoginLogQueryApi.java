package com.panda.api.log;

import com.panda.api.log.LoginLogVO;

/** Login history bridge for the authentication module; no HTTP or ORM pagination type. */
public interface LoginLogQueryApi {
    LogPage<LoginLogVO> findByUser(Long userId, int pageNo, int pageSize);
}
