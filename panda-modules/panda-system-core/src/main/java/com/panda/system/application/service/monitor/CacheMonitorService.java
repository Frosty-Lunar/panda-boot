package com.panda.system.application.service.monitor;

import com.panda.system.domain.vo.monitor.cache.CacheMonitorSnapshot;

import java.util.List;
import java.util.Map;

/**
 * 缓存监控服务接口
 * <p>提供基础的缓存监控功能</p>
 *
 * @author Panda
 * @since 2025-09-15
 */
public interface CacheMonitorService {

    /**
     * 获取仅由 Redis INFO 构建的轻量实时快照。
     *
     * @return 缓存实时快照
     */
    CacheMonitorSnapshot getSnapshot();

    /**
     * 获取缓存概览信息
     *
     * @return 缓存概览数据
     */
    Map<String, Object> getCacheOverview();

    /**
     * 获取缓存统计信息
     *
     * @return 缓存统计数据
     */
    Map<String, Object> getCacheStats();

    /**
     * 获取缓存配置信息
     *
     * @return 缓存配置信息
     */
    Map<String, Object> getCacheConfig();

    /**
     * 清空指定缓存
     *
     * @param cacheName 缓存名称
     */
    void clearCache(String cacheName);

    /**
     * 清空所有缓存
     */
    void clearAllCache();

    /**
     * 获取缓存健康状态
     *
     * @return 健康状态信息
     */
    Map<String, Object> getCacheHealth();

    /**
     * 按模式搜索键
     *
     * @param pattern 匹配模式
     * @param limit   返回数量限制
     * @return 匹配的键列表
     */
    Map<String, Object> getKeysByPattern(String pattern, int limit);

    /**
     * 获取缓存键元数据。为避免敏感数据泄露，不返回缓存值。
     *
     * @param keyName 键名
     * @return 键详情
     */
    Map<String, Object> getKeyDetail(String keyName);

    /**
     * 按模式清空缓存
     *
     * @param pattern 匹配模式
     * @return 删除的键数量
     */
    long clearByPattern(String pattern);

    /**
     * 批量删除指定键
     *
     * @param keys 待删除的键列表
     * @return 实际删除的键数量
     */
    long deleteKeys(List<String> keys);
}
