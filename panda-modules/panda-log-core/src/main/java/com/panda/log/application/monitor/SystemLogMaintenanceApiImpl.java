package com.panda.log.application.monitor;

import com.panda.api.log.SystemLogMaintenanceApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 将跨模块日志维护请求委托给系统日志服务。
 */
@Service
@RequiredArgsConstructor
public class SystemLogMaintenanceApiImpl implements SystemLogMaintenanceApi {

    private final SystemApiLogService systemApiLogService;
    private final SystemLoginLogService systemLoginLogService;

    @Override
    public int cleanExpiredApiLogs(int retainDays) {
        return systemApiLogService.cleanExpiredLogs(retainDays);
    }

    @Override
    public int cleanExpiredLoginLogs(int retainDays) {
        return systemLoginLogService.deleteOldLogs(retainDays);
    }
}
