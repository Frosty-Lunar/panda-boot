package com.panda.system.application.service.monitor;

import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import com.panda.system.domain.vo.monitor.SystemProcessVO;

import java.util.List;

/**
 * 系统监控服务接口
 */
public interface SystemMonitorService {

    /**
     * 获取系统监控摘要
     *
     * @return 系统监控摘要
     */
    SystemMonitorSummaryVO getSystemSummary();

    /**
     * 获取系统进程 Top N（按 CPU 使用率降序）
     *
     * @param limit 数量，默认 20
     * @return 进程列表
     */
    List<SystemProcessVO> getTopProcesses(int limit);
}
