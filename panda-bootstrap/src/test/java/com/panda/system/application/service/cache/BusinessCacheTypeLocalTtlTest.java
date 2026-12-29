package com.panda.system.application.service.cache;

import com.panda.framework.cache.BusinessCacheType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分区 L1 TTL 契约：分区可以覆盖全局兜底值，未声明则回落到全局。
 *
 * <p>这组断言锁定「鉴权相关分区必须比静态分区活得更短」这一安全性质，
 * 防止后续把权限分区调整成静态档而扩大广播失效时的陈旧窗口。</p>
 */
class BusinessCacheTypeLocalTtlTest {

    @Test
    @DisplayName("未声明 TTL 的分区返回 INHERIT，由全局配置兜底")
    void inheritsWhenNotDeclared() {
        BusinessCacheType<String> type = BusinessCacheType.value("cache:inherit", String.class);
        assertEquals(BusinessCacheType.INHERIT_LOCAL_TTL, type.localTtlSeconds());
    }

    @Test
    @DisplayName("value/list/set 三种工厂都能声明专属 TTL")
    void supportsDeclaredTtlOnAllFactories() {
        assertEquals(60L, BusinessCacheType.value("a", String.class, 60L).localTtlSeconds());
        assertEquals(120L, BusinessCacheType.list("b", String.class, 120L).localTtlSeconds());
        assertEquals(180L, BusinessCacheType.set("c", Long.class, 180L).localTtlSeconds());
    }

    @Test
    @DisplayName("负数 TTL 属于配置错误，构造期即拒绝")
    void rejectsNegativeTtl() {
        assertThrows(IllegalArgumentException.class,
                () -> BusinessCacheType.value("bad", String.class, -1L));
    }

    @Test
    @DisplayName("鉴权与本人偏好分区必须比静态分区活得更短")
    void authorizationPartitionsOutliveNothing() {
        List<BusinessCacheType<?>> authorizationPartitions = List.of(
                SystemBusinessCacheTypes.USER_PERMISSION_CODES,
                SystemBusinessCacheTypes.USER_MENU_TREE,
                SystemBusinessCacheTypes.ROLE_MENUS,
                SystemBusinessCacheTypes.USER_ROLE_IDS,
                SystemBusinessCacheTypes.UI_PREFERENCE_DOCUMENT);
        List<BusinessCacheType<?>> staticPartitions = List.of(
                SystemBusinessCacheTypes.CONFIG_VALUE,
                SystemBusinessCacheTypes.DICT_TYPE_INFO,
                SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED);

        long longestAuthorization = authorizationPartitions.stream()
                .mapToLong(BusinessCacheType::localTtlSeconds).max().orElseThrow();
        long shortestStatic = staticPartitions.stream()
                .mapToLong(BusinessCacheType::localTtlSeconds).min().orElseThrow();

        assertTrue(longestAuthorization < shortestStatic,
                "鉴权分区的 L1 TTL 必须严格短于静态分区，实际: 鉴权="
                        + longestAuthorization + "s, 静态=" + shortestStatic + "s");
    }

    @Test
    @DisplayName("所有已注册分区都声明了专属 TTL，不再隐式依赖全局配置")
    void everyRegisteredPartitionDeclaresTtl() {
        List<BusinessCacheType<?>> all = List.of(
                SystemBusinessCacheTypes.CONFIG_VALUE,
                SystemBusinessCacheTypes.UI_PREFERENCE_DOCUMENT,
                SystemBusinessCacheTypes.USER_INFO,
                SystemBusinessCacheTypes.USER_ROLE_IDS,
                SystemBusinessCacheTypes.USER_ROLES,
                SystemBusinessCacheTypes.USER_ROLE_RELATIONS,
                SystemBusinessCacheTypes.USER_PERMISSION_CODES,
                SystemBusinessCacheTypes.USER_MENU_TREE,
                SystemBusinessCacheTypes.ROLE_INFO,
                SystemBusinessCacheTypes.ROLE_LIST_ENABLED,
                SystemBusinessCacheTypes.ROLE_MENUS,
                SystemBusinessCacheTypes.MENU_INFO,
                SystemBusinessCacheTypes.MENU_LIST_ENABLED,
                SystemBusinessCacheTypes.DICT_TYPE_INFO,
                SystemBusinessCacheTypes.DICT_TYPE_LIST_ALL,
                SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID,
                SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE,
                SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED,
                SystemBusinessCacheTypes.DICT_ITEM_INFO);

        List<String> undeclared = all.stream()
                .filter(type -> type.localTtlSeconds() <= BusinessCacheType.INHERIT_LOCAL_TTL)
                .map(BusinessCacheType::cacheName)
                .toList();

        assertTrue(undeclared.isEmpty(), "以下分区未声明专属 L1 TTL: " + undeclared);
    }
}
