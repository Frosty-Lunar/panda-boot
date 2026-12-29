package com.panda.controller;

import com.panda.system.interfaces.web.SystemDictItemController;
import com.panda.common.constant.DictTypeConstants;
import com.panda.common.exception.BusinessException;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.application.service.SystemDictItemService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemDictItemControllerTest {

    @Mock
    private SystemDictItemService systemDictItemService;

    private SystemDictItemController systemDictItemController;

    @BeforeEach
    void setUp() {
        systemDictItemController = new SystemDictItemController(systemDictItemService);
    }

    @Test
    void listAllEnabledDictItemsReturnsTheServiceResponse() {
        List<QueryAllSystemDictVO> expected = List.of(dictItem(DictTypeConstants.LOGIN_STATUS, "1"));
        when(systemDictItemService.listAllEnabledDictItems()).thenReturn(expected);

        CommonResult<List<QueryAllSystemDictVO>> result = systemDictItemController.listAllEnabledDictItems();

        assertSame(expected, result.getData());
        verify(systemDictItemService).listAllEnabledDictItems();
    }

    @Test
    void getDictDataVersionDelegatesToTheService() {
        when(systemDictItemService.getDictDataVersion()).thenReturn(7L);

        CommonResult<Long> result = systemDictItemController.getDictDataVersion();

        assertSame(7L, result.getData());
        verify(systemDictItemService).getDictDataVersion();
    }

    @Test
    void listDictItemsByTypeCodesTrimsAndIgnoresBlankCodes() {
        List<String> typeCodes = List.of(DictTypeConstants.LOGIN_STATUS, DictTypeConstants.LOGIN_TYPE);
        List<QueryAllSystemDictVO> expected = List.of(dictItem(DictTypeConstants.LOGIN_STATUS, "1"));
        when(systemDictItemService.listDictItemsByTypeCodes(typeCodes)).thenReturn(expected);

        CommonResult<List<QueryAllSystemDictVO>> result = systemDictItemController
                .listDictItemsByTypeCodes(" login_status, , login_type, ");

        assertSame(expected, result.getData());
        verify(systemDictItemService).listDictItemsByTypeCodes(typeCodes);
    }

    @Test
    void listDictItemsByTypeCodesPassesAnEmptyListWhenNoCodeIsProvided() {
        List<QueryAllSystemDictVO> expected = List.of();
        when(systemDictItemService.listDictItemsByTypeCodes(List.of())).thenReturn(expected);

        CommonResult<List<QueryAllSystemDictVO>> result = systemDictItemController.listDictItemsByTypeCodes(" , ");

        assertSame(expected, result.getData());
        verify(systemDictItemService).listDictItemsByTypeCodes(List.of());
    }

    @Test
    void listDictItemsByTypeCodesRejectsMoreThanOneHundredDistinctCodes() {
        String codes = java.util.stream.IntStream.range(0, 101)
                .mapToObj(index -> "type_" + index)
                .collect(java.util.stream.Collectors.joining(","));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemDictItemController.listDictItemsByTypeCodes(codes));

        org.junit.jupiter.api.Assertions.assertEquals("一次最多查询100个字典类型编码", exception.getMessage());
    }

    @Test
    void refreshDictCacheReturnsTheServiceResult() {
        when(systemDictItemService.refreshDictCache()).thenReturn(Boolean.TRUE);

        CommonResult<Boolean> result = systemDictItemController.refreshDictCache();

        assertTrue(result.getData());
        verify(systemDictItemService).refreshDictCache();
    }

    private static QueryAllSystemDictVO dictItem(String typeCode, String value) {
        return QueryAllSystemDictVO.builder()
                .typeCode(typeCode)
                .value(value)
                .build();
    }
}
