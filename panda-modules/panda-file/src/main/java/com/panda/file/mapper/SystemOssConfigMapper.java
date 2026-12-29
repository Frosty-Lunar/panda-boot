package com.panda.file.mapper;

import com.panda.file.domain.entity.SystemOssConfig;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

import static com.panda.file.domain.entity.table.SystemOssConfigTableDef.SYSTEM_OSS_CONFIG;

@Mapper
public interface SystemOssConfigMapper extends BaseMapper<SystemOssConfig> {

    /**
     * 查询唯一活动存储配置。
     */
    default SystemOssConfig selectActive() {
        return selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_OSS_CONFIG.ACTIVE.eq(true))
                .limit(1));
    }

    /**
     * 查询唯一活动存储配置并加行锁，用于激活切换的并发控制。
     */
    default SystemOssConfig selectActiveForUpdate() {
        return selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_OSS_CONFIG.ACTIVE.eq(true))
                .forUpdate());
    }

    /**
     * 按 ID 加行锁读取配置，用于更新与删除前的并发校验。
     */
    default SystemOssConfig selectByIdForUpdate(Long id) {
        return selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_OSS_CONFIG.ID.eq(id))
                .forUpdate());
    }

    /**
     * 切换活动存储标记，返回受影响行数。update_time/updater 由 UpdateListener 统一填充。
     */
    default int updateActive(Long id, boolean active) {
        SystemOssConfig patch = new SystemOssConfig();
        patch.setActive(active);
        return updateByQuery(patch, QueryWrapper.create().where(SYSTEM_OSS_CONFIG.ID.eq(id)));
    }

    /**
     * 更新存储配置的业务字段（显式写库，null 也会覆盖），健康状态不受影响。
     * update_time/updater 交由 UpdateListener 统一维护——链式更新里显式 set UPDATE_TIME
     * 会与监听器自动填充的审计字段重复入参，导致参数下标越界（Flex 参数与占位符错位）。
     */
    default int updateConfiguration(SystemOssConfig config) {
        return UpdateChain.of(SystemOssConfig.class)
                .set(SYSTEM_OSS_CONFIG.NAME, config.getName())
                .set(SYSTEM_OSS_CONFIG.STORAGE_TYPE, config.getStorageType())
                .set(SYSTEM_OSS_CONFIG.ENDPOINT, config.getEndpoint())
                .set(SYSTEM_OSS_CONFIG.REGION, config.getRegion())
                .set(SYSTEM_OSS_CONFIG.ACCESS_KEY_ID, config.getAccessKeyId())
                .set(SYSTEM_OSS_CONFIG.ACCESS_KEY_SECRET, config.getAccessKeySecret())
                .set(SYSTEM_OSS_CONFIG.BUCKET_NAME, config.getBucketName())
                .set(SYSTEM_OSS_CONFIG.PATH_PREFIX, config.getPathPrefix())
                .set(SYSTEM_OSS_CONFIG.PUBLIC_BASE_URL, config.getPublicBaseUrl())
                .set(SYSTEM_OSS_CONFIG.PATH_STYLE_ACCESS_ENABLED, config.getPathStyleAccessEnabled())
                .set(SYSTEM_OSS_CONFIG.LOCAL_ROOT_PATH, config.getLocalRootPath())
                .set(SYSTEM_OSS_CONFIG.PRIORITY, config.getPriority())
                .set(SYSTEM_OSS_CONFIG.STATUS, config.getStatus())
                .set(SYSTEM_OSS_CONFIG.REMARK, config.getRemark())
                .where(SYSTEM_OSS_CONFIG.ID.eq(config.getId()))
                .update() ? 1 : 0;
    }

    /**
     * 以单条更新记录 OSS 健康检查成功，清空连续失败状态。
     */
    default int markHealthSuccess(Long id, LocalDateTime checkTime, Integer healthAvailable) {
        return UpdateChain.of(SystemOssConfig.class)
                .set(SYSTEM_OSS_CONFIG.HEALTH_STATUS, healthAvailable)
                .set(SYSTEM_OSS_CONFIG.LAST_CHECK_TIME, checkTime)
                .set(SYSTEM_OSS_CONFIG.LAST_SUCCESS_TIME, checkTime)
                .set(SYSTEM_OSS_CONFIG.FAILURE_COUNT, 0)
                .set(SYSTEM_OSS_CONFIG.LAST_ERROR_MESSAGE, null)
                .where(SYSTEM_OSS_CONFIG.ID.eq(id))
                .update() ? 1 : 0;
    }

    /**
     * 以单条更新记录 OSS 健康检查失败，setRaw 保证并发检测下失败次数原子累加。
     */
    default int markHealthFailure(Long id, LocalDateTime checkTime, Integer healthUnavailable, String errorMessage) {
        return UpdateChain.of(SystemOssConfig.class)
                .set(SYSTEM_OSS_CONFIG.HEALTH_STATUS, healthUnavailable)
                .set(SYSTEM_OSS_CONFIG.LAST_CHECK_TIME, checkTime)
                .set(SYSTEM_OSS_CONFIG.LAST_FAILURE_TIME, checkTime)
                .setRaw(SYSTEM_OSS_CONFIG.FAILURE_COUNT, "COALESCE(failure_count, 0) + 1")
                .set(SYSTEM_OSS_CONFIG.LAST_ERROR_MESSAGE, errorMessage)
                .where(SYSTEM_OSS_CONFIG.ID.eq(id))
                .update() ? 1 : 0;
    }
}
