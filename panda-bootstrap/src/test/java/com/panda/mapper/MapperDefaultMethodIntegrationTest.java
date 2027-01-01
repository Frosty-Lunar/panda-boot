package com.panda.mapper;

import com.panda.file.infrastructure.persistence.dataobject.SystemOssConfigDO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.log.store.mysql.mapper.SystemApiLogMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemDictItemMapper;
import com.panda.file.infrastructure.persistence.mapper.SystemOssConfigMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证以接口 default 方法实现的 MyBatis-Flex 查询能真实下发到数据库并完成 VO 映射。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class MapperDefaultMethodIntegrationTest {

    @Autowired
    private SystemDictItemMapper systemDictItemMapper;

    @Autowired
    private SystemOssConfigMapper systemOssConfigMapper;

    @Autowired
    private SystemApiLogMapper systemApiLogMapper;

    @Test
    void dictJoinedColumnsMapIntoVoThroughDefaultMethod() {
        List<QueryAllSystemDictVO> items = systemDictItemMapper.selectAllEnabledWithType();

        assertNotNull(items);
        if (!items.isEmpty()) {
            QueryAllSystemDictVO first = items.getFirst();
            assertNotNull(first.getDictItemId());
            assertNotNull(first.getTypeCode());
        }
    }

    @Test
    void ossActiveConfigQueryExecutesThroughDefaultMethod() {
        SystemOssConfigDO active = systemOssConfigMapper.selectActive();

        if (active != null) {
            assertNotNull(active.getId());
            assertEquals(Boolean.TRUE, active.getActive());
        }
        // 加行锁查询只验证 SQL 可执行（FOR UPDATE 在自动提交下立即释放）
        systemOssConfigMapper.selectByIdForUpdate(1L);
    }

    @Test
    void deleteExpiredBeforeWithEpochCutoffDeletesNothing() {
        assertEquals(0, systemApiLogMapper.deleteExpiredBefore(LocalDateTime.of(1970, 1, 1, 0, 0)));
    }
}
