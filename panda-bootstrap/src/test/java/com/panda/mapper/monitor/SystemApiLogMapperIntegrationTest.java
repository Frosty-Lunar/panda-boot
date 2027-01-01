package com.panda.mapper.monitor;

import com.panda.log.store.mysql.mapper.SystemApiLogMapper;
import com.panda.log.store.mysql.ApiLogStatsRow;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class SystemApiLogMapperIntegrationTest {

    @Autowired
    private SystemApiLogMapper systemApiLogMapper;

    @Test
    void statsAggregateMapsEveryAliasedColumnIntoVo() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();

        ApiLogStatsRow stats = systemApiLogMapper.selectStats(todayStart, todayStart.plusDays(1));

        // 驼峰映射失效时 MyBatis 会因整行无法映射而返回 null，服务层再兜底成全 0，页面显示全 0
        assertNotNull(stats);
        assertNotNull(stats.getTotalCount());
        assertNotNull(stats.getSuccessCount());
        assertNotNull(stats.getFailCount());
        assertNotNull(stats.getAvgDuration());
        assertNotNull(stats.getTodayCount());
        assertNotNull(stats.getTodaySuccessRate());

        assertEquals(stats.getTotalCount(), stats.getSuccessCount() + stats.getFailCount());
        assertTrue(stats.getTodayCount() <= stats.getTotalCount());
        assertTrue(stats.getTodaySuccessRate() >= 0.0 && stats.getTodaySuccessRate() <= 1.0);
    }
}
