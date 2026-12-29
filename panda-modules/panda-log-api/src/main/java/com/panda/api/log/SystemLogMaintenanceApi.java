package com.panda.api.log;

/**
 * 系统日志维护的跨模块契约。
 */
public interface SystemLogMaintenanceApi {

    int cleanExpiredApiLogs(int retainDays);

    int cleanExpiredLoginLogs(int retainDays);
}
