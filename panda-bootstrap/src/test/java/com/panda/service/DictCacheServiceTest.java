package com.panda.service;

import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.DictCacheService;
import com.panda.common.constant.CacheConstant;
import com.panda.common.constant.DictTypeConstants;
import com.panda.framework.cache.BusinessCacheStore;
import com.panda.framework.cache.CacheProperties;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.repository.SystemDictItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DictCacheServiceTest {

    @Mock
    private SystemDictItemRepository systemDictItemRepository;
    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private BusinessCacheStore businessCacheStore;

    private DictCacheService dictCacheService;

    @BeforeEach
    void setUp() {
        dictCacheService = new DictCacheService(systemDictItemRepository, systemCacheService);
    }

    @Test
    void blankTypeCodeReturnsEmptyWithoutReadingTheSharedCache() {
        assertEquals(List.of(), dictCacheService.getDictDataList(" "));

        verifyNoInteractions(systemCacheService, systemDictItemRepository);
    }

    @Test
    void missingOrDisabledDictionaryDataIsFilteredByEnabledItemAndTypePredicates() {
        when(systemCacheService.getOrLoad(
                eq(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE),
                eq(DictTypeConstants.LOGIN_STATUS),
                any(SystemCacheService.Loader.class),
                eq(CacheConstant.CACHE_TTL_EXTRA_LONG),
                any()
        )).thenAnswer(invocation -> invocation.getArgument(2, SystemCacheService.Loader.class).load());
        when(systemDictItemRepository.listEnabledByTypeCode(DictTypeConstants.LOGIN_STATUS)).thenReturn(List.of());

        assertEquals(List.of(), dictCacheService.getDictDataList(DictTypeConstants.LOGIN_STATUS));

        verify(systemDictItemRepository).listEnabledByTypeCode(DictTypeConstants.LOGIN_STATUS);
    }

    @Test
    void typeIdDictionaryDataUsesExplicitProjectionMapper() {
        long dictTypeId = 2L;
        DictDataVO item = DictDataVO.builder()
                .dictItemId(4L).dictTypeId(dictTypeId).typeCode(DictTypeConstants.COMMON_STATUS)
                .value("0").labelZhCn("启用").labelEn("Enabled").status(0).sort(1).build();
        when(systemCacheService.getOrLoad(
                eq(SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID),
                eq(String.valueOf(dictTypeId)),
                any(SystemCacheService.Loader.class),
                eq(CacheConstant.CACHE_TTL_EXTRA_LONG),
                any()
        )).thenAnswer(invocation -> invocation.getArgument(2, SystemCacheService.Loader.class).load());
        when(systemDictItemRepository.listEnabledByTypeId(dictTypeId)).thenReturn(List.of(item));

        assertEquals(List.of(item), dictCacheService.getDictDataList(dictTypeId));

        verify(systemDictItemRepository).listEnabledByTypeId(dictTypeId);
    }


    @Test
    void typeCodeBatchUsesOneAggregateCacheReadAndPreservesRequestedOrder() {
        QueryAllSystemDictVO loginSuccess = QueryAllSystemDictVO.builder()
                .dictItemId(1L).typeCode("login_status").value("0").build();
        QueryAllSystemDictVO userEnabled = QueryAllSystemDictVO.builder()
                .dictItemId(2L).typeCode("common_status").value("0").build();
        QueryAllSystemDictVO loginFailed = QueryAllSystemDictVO.builder()
                .dictItemId(3L).typeCode("login_status").value("1").build();
        when(systemCacheService.getOrLoad(
                eq(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED),
                eq(CacheConstant.CACHE_KEY_ALL),
                any(SystemCacheService.Loader.class),
                eq(CacheConstant.CACHE_TTL_EXTRA_LONG),
                any()
        )).thenReturn(List.of(loginSuccess, userEnabled, loginFailed));

        List<QueryAllSystemDictVO> result = dictCacheService.getDictItemsByTypeCodes(
                List.of(" common_status ", "login_status", "login_status", " ")
        );

        assertEquals(List.of(userEnabled, loginSuccess, loginFailed), result);
        verify(systemCacheService).getOrLoad(
                eq(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED),
                eq(CacheConstant.CACHE_KEY_ALL),
                any(SystemCacheService.Loader.class),
                eq(CacheConstant.CACHE_TTL_EXTRA_LONG),
                any()
        );
        verifyNoInteractions(systemDictItemRepository);
    }

    @Test
    void blankTypeCodeBatchDoesNotReadCache() {
        assertEquals(List.of(), dictCacheService.getDictItemsByTypeCodes(List.of(" ", "")));

        verifyNoInteractions(systemCacheService, systemDictItemRepository);
    }

    @Test
    void incompleteAggregateCacheIsEvictedAndRebuiltBeforeDictionaryResponse() {
        CacheProperties cacheProperties = new CacheProperties();
        SystemCacheService realCacheService = new SystemCacheService(
                businessCacheStore, cacheProperties, null, tools.jackson.databind.json.JsonMapper.builder().build()
        );
        DictCacheService realDictCacheService = new DictCacheService(systemDictItemRepository, realCacheService);
        QueryAllSystemDictVO incompleteCachedItem = QueryAllSystemDictVO.builder().value("0").status(0).build();
        QueryAllSystemDictVO completeSourceItem = QueryAllSystemDictVO.builder()
                .dictItemId(1L).dictTypeId(2L).typeCode(DictTypeConstants.COMMON_STATUS)
                .value("0").labelZhCn("启用").labelEn("Enabled").status(0).sort(1).build();
        String fullKey = "PANDA:CACHE:dict:item:all-enabled:all";
        when(businessCacheStore.get(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, fullKey))
                .thenReturn(List.of(incompleteCachedItem), null);
        when(systemDictItemRepository.listAllEnabledWithType()).thenReturn(List.of(completeSourceItem));

        List<QueryAllSystemDictVO> result = realDictCacheService.getDictItemsByTypeCodes(
                List.of(DictTypeConstants.COMMON_STATUS)
        );

        assertEquals(List.of(completeSourceItem), result);
        verify(businessCacheStore).deleteStrict(fullKey);
        verify(systemDictItemRepository).listAllEnabledWithType();
    }

    @Test
    void aggregateCacheMissingEnglishLabelIsEvictedAndRebuilt() {
        CacheProperties cacheProperties = new CacheProperties();
        SystemCacheService realCacheService = new SystemCacheService(
                businessCacheStore, cacheProperties, null, tools.jackson.databind.json.JsonMapper.builder().build()
        );
        DictCacheService realDictCacheService = new DictCacheService(systemDictItemRepository, realCacheService);
        QueryAllSystemDictVO incompleteCachedItem = QueryAllSystemDictVO.builder()
                .dictItemId(1L).dictTypeId(2L).typeCode(DictTypeConstants.COMMON_STATUS)
                .value("0").labelZhCn("启用").status(0).sort(1).build();
        QueryAllSystemDictVO completeSourceItem = QueryAllSystemDictVO.builder()
                .dictItemId(1L).dictTypeId(2L).typeCode(DictTypeConstants.COMMON_STATUS)
                .value("0").labelZhCn("启用").labelEn("Enabled").status(0).sort(1).build();
        String fullKey = "PANDA:CACHE:dict:item:all-enabled:all";
        when(businessCacheStore.get(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, fullKey))
                .thenReturn(List.of(incompleteCachedItem), null);
        when(systemDictItemRepository.listAllEnabledWithType()).thenReturn(List.of(completeSourceItem));

        List<QueryAllSystemDictVO> result = realDictCacheService.getDictItemsByTypeCodes(
                List.of(DictTypeConstants.COMMON_STATUS)
        );

        assertEquals(List.of(completeSourceItem), result);
        verify(businessCacheStore).deleteStrict(fullKey);
        verify(systemDictItemRepository).listAllEnabledWithType();
    }

    @Test
    void aggregateCacheMissingSortIsEvictedAndRebuilt() {
        CacheProperties cacheProperties = new CacheProperties();
        SystemCacheService realCacheService = new SystemCacheService(
                businessCacheStore, cacheProperties, null, tools.jackson.databind.json.JsonMapper.builder().build()
        );
        DictCacheService realDictCacheService = new DictCacheService(systemDictItemRepository, realCacheService);
        QueryAllSystemDictVO incompleteCachedItem = QueryAllSystemDictVO.builder()
                .dictItemId(1L).dictTypeId(2L).typeCode(DictTypeConstants.COMMON_STATUS)
                .value("0").labelZhCn("启用").labelEn("Enabled").status(0).build();
        QueryAllSystemDictVO completeSourceItem = QueryAllSystemDictVO.builder()
                .dictItemId(1L).dictTypeId(2L).typeCode(DictTypeConstants.COMMON_STATUS)
                .value("0").labelZhCn("启用").labelEn("Enabled").status(0).sort(1).build();
        String fullKey = "PANDA:CACHE:dict:item:all-enabled:all";
        when(businessCacheStore.get(SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, fullKey))
                .thenReturn(List.of(incompleteCachedItem), null);
        when(systemDictItemRepository.listAllEnabledWithType()).thenReturn(List.of(completeSourceItem));

        List<QueryAllSystemDictVO> result = realDictCacheService.getDictItemsByTypeCodes(
                List.of(DictTypeConstants.COMMON_STATUS)
        );

        assertEquals(List.of(completeSourceItem), result);
        verify(businessCacheStore).deleteStrict(fullKey);
        verify(systemDictItemRepository).listAllEnabledWithType();
    }

}
