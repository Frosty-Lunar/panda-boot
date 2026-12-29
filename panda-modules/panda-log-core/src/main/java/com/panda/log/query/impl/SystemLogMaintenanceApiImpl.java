package com.panda.log.query.impl;

import com.panda.api.log.SystemLogMaintenanceApi;
import com.panda.log.query.SystemApiLogService;
import com.panda.log.query.SystemLoginLogService;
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
