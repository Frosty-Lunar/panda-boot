package com.panda.common.constant;

/**
 * 通用常量
 */
public class CommonConstant {

    /**
     * 根节点
     */
    public static final Long ID_ROOT = 0L;

    /**
     * 内置超级管理员账号
     */
    public static final String SUPER_ADMIN_USERNAME = "SuperAdmin";

    /**
     * 默认头像地址
     */
    public static final String DEFAULT_AVATAR = "https://lyy20250724.oss-cn-shenzhen.aliyuncs.com/20250724/default-avatar_1753371485375.png";

    /**
     * 单次同步导出的最大行数，避免大表一次性加载耗尽服务内存。
     */
    public static final int MAX_EXPORT_ROWS = 10_000;

    /**
     * 单次同步导入的最大行数，避免恶意或误操作文件占满应用内存和事务资源。
     */
    public static final int MAX_IMPORT_ROWS = 10_000;

    /**
     * 单次批量操作的最大记录数，避免超长请求和大事务占用过多资源。
     */
    public static final int MAX_BATCH_OPERATION_SIZE = 1_000;
}
