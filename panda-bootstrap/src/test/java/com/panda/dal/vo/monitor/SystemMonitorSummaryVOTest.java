package com.panda.dal.vo.monitor;

import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SystemMonitorSummaryVOTest {

    @Test
    void sectionEqualityIncludesInheritedErrorMessage() {
        SystemMonitorSummaryVO.OverviewVO healthy = new SystemMonitorSummaryVO.OverviewVO();
        SystemMonitorSummaryVO.OverviewVO failed = new SystemMonitorSummaryVO.OverviewVO();
        failed.setErrorMessage("collection failed");

        assertNotEquals(healthy, failed);
    }
}
