package com.panda.system.application.service.dashboard;

import com.panda.system.domain.vo.dashboard.AnalysisDataVO;
import com.panda.system.domain.vo.dashboard.WorkspaceDataVO;

/**
 * 仪表盘分析业务 Service 接口
 */
public interface DashboardService {

    /**
     * 获取仪表盘分析真实数据（100% 真实，无模拟数据）
     *
     * @return 统计数据 VO
     */
    AnalysisDataVO getAnalysisData();

    /**
     * 获取工作台聚合数据：当前管理员最近登录记录 + 系统运行摘要。
     * 权限校验由 Controller 层接口级注解完成，本方法只负责聚合取数；
     * 各数据块取数失败独立兜底，互不影响。
     *
     * @return 工作台聚合数据 VO
     */
    WorkspaceDataVO getWorkspaceData();
}
