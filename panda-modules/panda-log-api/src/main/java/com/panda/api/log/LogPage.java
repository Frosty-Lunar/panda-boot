package com.panda.api.log;

import java.util.List;

/** Framework-free page; pagination requests never leak PageParam or MyBatis Page. */
public record LogPage<T>(List<T> records, long total) {
    public LogPage {
        records = List.copyOf(records);
    }
}
