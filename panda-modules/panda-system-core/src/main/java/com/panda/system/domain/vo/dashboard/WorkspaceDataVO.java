package com.panda.system.domain.vo.dashboard;

import com.panda.api.log.LoginLogVO;
import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 工作台聚合数据 VO：登录动态与系统信息一次返回，减少首屏请求数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "工作台聚合数据")
public class WorkspaceDataVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "当前管理员最近登录记录（无登录日志查看权限时为空列表）")
    private List<LoginLogVO> loginLogs;

    @Schema(description = "系统运行摘要（无监控查看权限时为 null）")
    private SystemMonitorSummaryVO systemInfo;
}
