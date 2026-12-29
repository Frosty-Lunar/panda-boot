package com.panda.common.constant;

/**
 * 权限常量类
 *
 * @author SuperElara
 * @date 2025/09/18
 */
public class PermissionConstants {

    // ========== 系统管理 ==========

    // OSS 配置管理
    public static final String SYSTEM_OSS_CONFIG_QUERY = "system:oss-config:query";
    public static final String SYSTEM_OSS_CONFIG_FIND = "system:oss-config:find";
    public static final String SYSTEM_OSS_CONFIG_ADD = "system:oss-config:add";
    public static final String SYSTEM_OSS_CONFIG_UPDATE = "system:oss-config:update";
    public static final String SYSTEM_OSS_CONFIG_DELETE = "system:oss-config:delete";
    public static final String SYSTEM_OSS_CONFIG_UPDATE_STATUS = "system:oss-config:update-status";
    public static final String SYSTEM_OSS_CONFIG_CHECK = "system:oss-config:check";
    public static final String SYSTEM_OSS_CONFIG_ACTIVATE = "system:oss-config:activate";

    // 登录日志管理
    public static final String MONITOR_LOGIN_LOG_PAGE = "monitor:loginLog:page";
    public static final String MONITOR_LOGIN_LOG_GET = "monitor:loginLog:get";
    public static final String MONITOR_LOGIN_LOG_DELETE = "monitor:loginLog:deleteLoginLog";
    public static final String MONITOR_LOGIN_LOG_BATCH_DELETE = "monitor:loginLog:batchDeleteLoginLogs";
    public static final String MONITOR_LOGIN_LOG_EXPORT = "monitor:loginLog:export";

    // ========== 监控管理 ==========

    // 系统监控
    public static final String MONITOR_SYSTEM_QUERY = "monitor:system:query";

    // 缓存监控
    public static final String MONITOR_CACHE_OVERVIEW = "monitor:cache:overview";
    public static final String MONITOR_CACHE_STATS = "monitor:cache:stats";
    public static final String MONITOR_CACHE_CONFIG = "monitor:cache:config";
    public static final String MONITOR_CACHE_HEALTH = "monitor:cache:health";
    public static final String MONITOR_CACHE_QUERY = "monitor:cache:query";
    public static final String MONITOR_CACHE_CLEAR = "monitor:cache:clear";
    public static final String MONITOR_CACHE_CLEAR_ALL = "monitor:cache:clear-all";

    // 接口日志
    public static final String MONITOR_API_LOG_PAGE = "monitor:apiLog:page";
    public static final String MONITOR_API_LOG_DETAIL = "monitor:apiLog:detail";
    public static final String MONITOR_API_LOG_DELETE = "monitor:apiLog:delete";
    public static final String MONITOR_API_LOG_BATCH_DELETE = "monitor:apiLog:deleteBatch";
    public static final String MONITOR_API_LOG_CLEAR = "monitor:apiLog:clear";
    public static final String MONITOR_API_LOG_EXPORT = "monitor:apiLog:export";
    public static final String MONITOR_API_LOG_STATS = "monitor:apiLog:stats";
    public static final String MONITOR_API_LOG_CLEAN_EXPIRED = "monitor:apiLog:cleanExpired";

    // ========== 文件管理 ==========

    public static final String SYSTEM_FILE_UPLOAD = "system:file:upload";

    // 文件中心
    public static final String SYSTEM_FILE_CENTER_QUERY = "system:file-center:query";
    public static final String SYSTEM_FILE_CENTER_PREVIEW = "system:file-center:preview";
    public static final String SYSTEM_FILE_CENTER_DOWNLOAD = "system:file-center:download";
}
