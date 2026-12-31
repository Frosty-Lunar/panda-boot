package com.panda.service;

import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.DictCacheService;
import com.panda.common.constant.CacheConstant;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.repository.SystemDictItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * 批量字典查询对未知类型码的容错契约:
 * 未知的 typeCode 返回空列表而不是异常,已知码值按请求顺序返回且不重复。
 */
@ExtendWith(MockitoExtension.class)
class DictCacheServiceBatchQueryTest {

    @Mock
    private SystemDictItemRepository systemDictItemRepository;

    @Mock
    private SystemCacheService systemCacheService;

    @InjectMocks
    private DictCacheService dictCacheService;

    private void stubAllEnabledCache() {
        when(systemCacheService.getOrLoad(
                any(), any(), any(), anyLong(), any())).thenAnswer(invocation -> {
            SystemCacheService.Loader<?> loader = invocation.getArgument(2);
            return loader.load();
        });
    }

    private QueryAllSystemDictVO item(String typeCode, String value) {
        return QueryAllSystemDictVO.builder()
                .dictItemId(1L)
                .dictTypeId(2L)
                .typeCode(typeCode)
                .value(value)
                .labelZhCn("标签")
                .labelEn("label")
                .status(0)
                .sort(1)
                .build();
    }

    @Test
    void batchQuerySkipsUnknownTypeCodesAndKeepsRequestOrder() {
        stubAllEnabledCache();
        when(systemDictItemRepository.listAllEnabledWithType()).thenReturn(List.of(
                item("type_a", "1"),
                item("type_b", "2")
        ));

        List<QueryAllSystemDictVO> result =
                dictCacheService.getDictItemsByTypeCodes(List.of("nope", "type_b", "type_a", "gone"));

        assertEquals(List.of(
                item("type_b", "2"),
                item("type_a", "1")
        ), result);
    }

    @Test
    void batchQueryReturnsEmptyListWhenOnlyUnknownTypeCodesRequested() {
        stubAllEnabledCache();
        when(systemDictItemRepository.listAllEnabledWithType()).thenReturn(List.of(
                item("type_a", "1")
        ));

        assertTrue(dictCacheService.getDictItemsByTypeCodes(List.of("nope")).isEmpty());
    }

    @Test
    void batchQueryReturnsEmptyListForBlankTypeCodes() {
        assertTrue(dictCacheService.getDictItemsByTypeCodes(List.of("  ", "")).isEmpty());
        assertTrue(dictCacheService.getDictItemsByTypeCodes(List.of()).isEmpty());
    }

    @Test
    void batchQueryTreatsCacheConstantTtlAsLongSeconds() {
        stubAllEnabledCache();
        when(systemDictItemRepository.listAllEnabledWithType()).thenReturn(List.of());
        dictCacheService.getDictItemsByTypeCodes(List.of("type_a"));
        verifyCacheLoadedWithExtraLongTtl();
    }

    private void verifyCacheLoadedWithExtraLongTtl() {
        org.mockito.Mockito.verify(systemCacheService).getOrLoad(
                any(),
                any(),
                any(),
                eq(CacheConstant.CACHE_TTL_EXTRA_LONG),
                any());
    }

    private static <T> T eq(T value) {
        return org.mockito.ArgumentMatchers.eq(value);
    }
}
