package com.panda.service;

import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.DictDataVersionService;
import com.panda.common.constant.CacheConstant;
import com.panda.common.constant.DictTypeConstants;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class SystemCacheInvalidationServiceTest {

    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private DictDataVersionService dictDataVersionService;

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void menuUpdateInvalidationRunsOnlyAfterTransactionCommit() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateMenuUpdated(99L);

        verifyNoInteractions(systemCacheService);

        TransactionSynchronization synchronization = TransactionSynchronizationManager.getSynchronizations().getFirst();
        synchronization.afterCommit();

        verify(systemCacheService).evict(SystemBusinessCacheTypes.MENU_INFO, "99");
        verify(systemCacheService).evictAll(SystemBusinessCacheTypes.MENU_LIST_ENABLED);
        verify(systemCacheService).evictAll(SystemBusinessCacheTypes.USER_MENU_TREE, SystemBusinessCacheTypes.USER_PERMISSION_CODES);
    }

    @Test
    void dictItemMoveInvalidatesOldAndNewDictionaryLists() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateDictItemUpdated(10L, 1L, "login_status", 2L, "account_status");

        verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_INFO, "10");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID, "1");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE, "login_status");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID, "2");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE, "account_status");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, CacheConstant.CACHE_KEY_ALL);
        // 版本号必须在数据缓存驱逐之后再递增，否则客户端可能把旧缓存数据与新版本一起保存
        InOrder inOrder = inOrder(systemCacheService, dictDataVersionService);
        inOrder.verify(systemCacheService).evict(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, CacheConstant.CACHE_KEY_ALL);
        inOrder.verify(dictDataVersionService).bump();
    }

    @Test
    void userInvalidationEvictsUserInfoAndAllAuthorizationCacheVariants() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateUser(7L);

        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_INFO, "7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_ROLE_IDS, "7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_ROLES, "7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_ROLES, "admin:7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_ROLES, "user:7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_ROLE_RELATIONS, "7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_MENU_TREE, "admin:7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_MENU_TREE, "user:7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_PERMISSION_CODES, "admin:7");
        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_PERMISSION_CODES, "user:7");
        verifyNoMoreInteractions(systemCacheService);
    }

    @Test
    void roleUpdateInvalidatesTheDedicatedUserRoleRelationsPartition() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateRoleUpdated(5L);

        verify(systemCacheService).evict(SystemBusinessCacheTypes.ROLE_INFO, "5");
        verify(systemCacheService).evictAll(
                SystemBusinessCacheTypes.ROLE_LIST_ENABLED,
                SystemBusinessCacheTypes.ROLE_MENUS,
                SystemBusinessCacheTypes.USER_ROLE_IDS,
                SystemBusinessCacheTypes.USER_ROLES,
                SystemBusinessCacheTypes.USER_ROLE_RELATIONS,
                SystemBusinessCacheTypes.USER_MENU_TREE,
                SystemBusinessCacheTypes.USER_PERMISSION_CODES
        );
    }

    @Test
    void userInfoInvalidationEvictsOnlyUserInfo() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateUserInfo(7L);

        verify(systemCacheService).evict(SystemBusinessCacheTypes.USER_INFO, "7");
        verifyNoMoreInteractions(systemCacheService);
    }

    @Test
    void userInvalidationIgnoresNullUserIdWithoutTouchingRedis() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateUser(null);

        verifyNoInteractions(systemCacheService);
    }

    @Test
    void roleMenuInvalidationClearsRoleMenuPartitionAndDerivedAuthorizationCaches() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);

        invalidationService.invalidateRoleMenus(5L);

        verify(systemCacheService).evictAll(SystemBusinessCacheTypes.ROLE_MENUS);
        verify(systemCacheService).evictAll(SystemBusinessCacheTypes.USER_MENU_TREE, SystemBusinessCacheTypes.USER_PERMISSION_CODES);
    }

    @Test
    void dictInvalidationSurvivesRedisFailureWithoutFailingCommittedWrites() {
        SystemCacheInvalidationService invalidationService = new SystemCacheInvalidationService(systemCacheService, dictDataVersionService);
        // invalidateDictItemCreated 只做逐键驱逐(evict)，全部失败也不外抛
        doThrow(new IllegalStateException("redis down"))
                .when(systemCacheService).evict(any(), anyString());

        assertDoesNotThrow(() -> invalidationService.invalidateDictItemCreated(1L, DictTypeConstants.LOGIN_STATUS));
        // 驱逐逐个失败也不能跳过版本递增，否则客户端将长期滞留旧字典
        verify(dictDataVersionService).bump();
    }
}
