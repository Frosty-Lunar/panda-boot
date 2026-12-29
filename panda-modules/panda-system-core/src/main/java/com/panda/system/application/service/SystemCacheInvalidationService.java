package com.panda.system.application.service;

import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.BusinessCacheType;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;

/**
 * 统一业务缓存失效编排。
 * <p>业务服务只声明“哪个领域发生变化”，具体 Redis key 清理集中在这里，避免每个业务再拆一个 invalidator。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemCacheInvalidationService {

    private static final String LOGIN_TYPE_ADMIN = "admin";
    private static final String LOGIN_TYPE_USER = "user";

    private final SystemCacheService systemCacheService;
    private final DictDataVersionService dictDataVersionService;

    public void invalidateMenuCreated() {
        afterCommit(this::evictMenuDerivedCaches);
    }

    public void invalidateMenuUpdated(Long menuId) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.MENU_INFO, stringKey(menuId));
            evictMenuDerivedCaches();
        });
    }

    public void invalidateMenuDeleted(Long menuId) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.MENU_INFO, stringKey(menuId));
            evictMenuDerivedCaches();
            evictAllQuietly(SystemBusinessCacheTypes.ROLE_MENUS);
        });
    }

    public void invalidateRoleMenus(Long roleId) {
        afterCommit(() -> {
            evictAllQuietly(SystemBusinessCacheTypes.ROLE_MENUS);
            evictAuthorizationCaches();
        });
    }

    public void invalidateUser(Long userId) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.USER_INFO, stringKey(userId));
            evictUserAuthorizationCaches(userId);
        });
    }

    /**
     * 仅失效用户基础信息缓存，适用于登录时间、登录 IP 等不影响授权的数据更新。
     */
    public void invalidateUserInfo(Long userId) {
        afterCommit(() -> evictKey(SystemBusinessCacheTypes.USER_INFO, stringKey(userId)));
    }

    public void invalidateUsers(Collection<Long> userIds) {
        afterCommit(() -> userIds.stream()
                .filter(Objects::nonNull)
                .forEach(userId -> {
                    evictKey(SystemBusinessCacheTypes.USER_INFO, stringKey(userId));
                    evictUserAuthorizationCaches(userId);
                }));
    }

    public void invalidateUserRoles(Long userId) {
        afterCommit(() -> evictUserAuthorizationCaches(userId));
    }

    public void invalidateRoleCreated() {
        afterCommit(() -> evictAllQuietly(SystemBusinessCacheTypes.ROLE_LIST_ENABLED));
    }

    public void invalidateRoleUpdated(Long roleId) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.ROLE_INFO, stringKey(roleId));
            evictRoleDerivedCaches();
        });
    }

    public void invalidateRoleDeleted(Long roleId) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.ROLE_INFO, stringKey(roleId));
            evictRoleDerivedCaches();
        });
    }

    public void invalidateRolesDeleted(Collection<Long> roleIds) {
        afterCommit(() -> {
            roleIds.stream()
                    .filter(Objects::nonNull)
                    .forEach(roleId -> evictKey(SystemBusinessCacheTypes.ROLE_INFO, stringKey(roleId)));
            evictRoleDerivedCaches();
        });
    }

    public void invalidateDictTypeChanged(Long dictTypeId, String typeCode) {
        afterCommit(() -> {
            evictDictTypeCaches();
            evictDictItemCaches(dictTypeId, typeCode);
            evictAllEnabledDictItems();
            bumpDictDataVersion();
        });
    }

    public void invalidateDictItemCreated(Long dictTypeId, String typeCode) {
        afterCommit(() -> {
            evictDictItemCaches(dictTypeId, typeCode);
            evictAllEnabledDictItems();
            bumpDictDataVersion();
        });
    }

    public void invalidateDictItemUpdated(Long itemId, Long oldDictTypeId, String oldTypeCode,
                                          Long newDictTypeId, String newTypeCode) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.DICT_ITEM_INFO, stringKey(itemId));
            evictDictItemCaches(oldDictTypeId, oldTypeCode);
            if (!Objects.equals(oldDictTypeId, newDictTypeId) || !Objects.equals(oldTypeCode, newTypeCode)) {
                evictDictItemCaches(newDictTypeId, newTypeCode);
            }
            evictAllEnabledDictItems();
            bumpDictDataVersion();
        });
    }

    public void invalidateDictItemDeleted(Long itemId, Long dictTypeId, String typeCode) {
        afterCommit(() -> {
            evictKey(SystemBusinessCacheTypes.DICT_ITEM_INFO, stringKey(itemId));
            evictDictItemCaches(dictTypeId, typeCode);
            evictAllEnabledDictItems();
            bumpDictDataVersion();
        });
    }

    public void invalidateAllDictCaches() {
        afterCommit(() -> {
            evictDictTypeCaches();
            evictAllQuietly(
                    SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE,
                    SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID,
                    SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED,
                    SystemBusinessCacheTypes.DICT_ITEM_INFO
            );
            bumpDictDataVersion();
        });
    }

    private void afterCommit(Runnable task) {
        Runnable safeTask = () -> {
            try {
                task.run();
            } catch (RuntimeException exception) {
                // 事务已提交，失效失败绝不能把成功写操作变成对外的失败响应
                log.error("事务提交后的缓存失效执行失败，本实例 L1 已清理，其余靠 TTL 与读路径契约校验兜底", exception);
            }
        };
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeTask.run();
                }
            });
            return;
        }
        safeTask.run();
    }

    private void evictMenuDerivedCaches() {
        evictAllQuietly(SystemBusinessCacheTypes.MENU_LIST_ENABLED);
        evictAuthorizationCaches();
    }

    private void evictRoleDerivedCaches() {
        evictAllQuietly(
                SystemBusinessCacheTypes.ROLE_LIST_ENABLED,
                SystemBusinessCacheTypes.ROLE_MENUS,
                SystemBusinessCacheTypes.USER_ROLE_IDS,
                SystemBusinessCacheTypes.USER_ROLES,
                SystemBusinessCacheTypes.USER_ROLE_RELATIONS,
                SystemBusinessCacheTypes.USER_MENU_TREE,
                SystemBusinessCacheTypes.USER_PERMISSION_CODES
        );
    }

    private void evictAuthorizationCaches() {
        evictAllQuietly(
                SystemBusinessCacheTypes.USER_MENU_TREE,
                SystemBusinessCacheTypes.USER_PERMISSION_CODES
        );
    }

    private void evictUserAuthorizationCaches(Long userId) {
        if (userId == null) {
            return;
        }
        String userIdKey = String.valueOf(userId);
        evictKey(SystemBusinessCacheTypes.USER_ROLE_IDS, userIdKey);
        evictKey(SystemBusinessCacheTypes.USER_ROLES, userIdKey);
        evictKey(SystemBusinessCacheTypes.USER_ROLES, LOGIN_TYPE_ADMIN + ":" + userId);
        evictKey(SystemBusinessCacheTypes.USER_ROLES, LOGIN_TYPE_USER + ":" + userId);
        evictKey(SystemBusinessCacheTypes.USER_ROLE_RELATIONS, userIdKey);
        evictKey(SystemBusinessCacheTypes.USER_MENU_TREE, LOGIN_TYPE_ADMIN + ":" + userId);
        evictKey(SystemBusinessCacheTypes.USER_MENU_TREE, LOGIN_TYPE_USER + ":" + userId);
        evictKey(SystemBusinessCacheTypes.USER_PERMISSION_CODES, LOGIN_TYPE_ADMIN + ":" + userId);
        evictKey(SystemBusinessCacheTypes.USER_PERMISSION_CODES, LOGIN_TYPE_USER + ":" + userId);
    }

    private void evictDictTypeCaches() {
        evictAllQuietly(
                SystemBusinessCacheTypes.DICT_TYPE_INFO,
                SystemBusinessCacheTypes.DICT_TYPE_LIST_ALL
        );
    }

    private void evictDictItemCaches(Long dictTypeId, String typeCode) {
        evictKey(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID, stringKey(dictTypeId));
        evictKey(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE, typeCode);
    }

    private void evictAllEnabledDictItems() {
        evictKey(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, CacheConstant.CACHE_KEY_ALL);
    }

    /**
     * 必须在数据缓存全部驱逐之后再递增版本号：客户端看到新版本才会重新拉取，
     * 若版本先变而数据缓存未驱逐，客户端会把旧缓存数据与“新版本”一起存下来。
     */
    private void bumpDictDataVersion() {
        dictDataVersionService.bump();
    }

    private void evictKey(BusinessCacheType<?> cacheType, String key) {
        if (key != null) {
            evictQuietly(cacheType, key);
        }
    }

    /**
     * 静默驱逐单个键：失效发生在事务提交之后，Redis 故障不应把已提交的写操作
     * 变成对外的失败响应；本实例 L1 总是先清理，跨实例靠 TTL 与读路径契约校验兜底。
     */
    private void evictQuietly(BusinessCacheType<?> cacheType, String key) {
        try {
            systemCacheService.evict(cacheType, key);
        } catch (RuntimeException exception) {
            log.error("缓存键失效失败(不影响已提交事务): cacheType={}, key={}", cacheType.cacheName(), key, exception);
        }
    }

    private void evictAllQuietly(BusinessCacheType<?>... cacheTypes) {
        try {
            // 单分区时走单参重载，保持与逐分区调用一致的语义与监控可观测性
            if (cacheTypes.length == 1) {
                systemCacheService.evictAll(cacheTypes[0]);
            } else {
                systemCacheService.evictAll(cacheTypes);
            }
        } catch (RuntimeException exception) {
            log.error("缓存分区失效失败(不影响已提交事务): cacheTypes={}", Arrays.toString(cacheTypes), exception);
        }
    }

    private String stringKey(Object key) {
        return key == null ? null : String.valueOf(key);
    }

}
