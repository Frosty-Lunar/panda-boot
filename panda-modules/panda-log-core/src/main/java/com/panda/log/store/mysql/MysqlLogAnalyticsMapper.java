package com.panda.log.store.mysql;

import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface MysqlLogAnalyticsMapper {
    OverviewRow overview(@Param("todayStart") LocalDateTime todayStart,
                         @Param("tomorrowStart") LocalDateTime tomorrowStart);

    @Data
    class OverviewRow {
        private long visitTotal;
        private long visitToday;
        private long loginTotal;
        private long loginToday;
    }
}
