package com.panda.service.impl;

import com.panda.system.application.service.impl.DictLookupServiceImpl;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.application.service.DictCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DictLookupServiceImplTest {

    private static final String TYPE_CODE = "login_status";

    @Mock
    private DictCacheService dictCacheService;

    @InjectMocks
    private DictLookupServiceImpl dictLookupService;

    @Test
    void existsEnabledValueReturnsTrueWhenValueExists() {
        when(dictCacheService.getDictDataList(TYPE_CODE)).thenReturn(List.of(dictData("1", "成功", "Success")));

        assertTrue(dictLookupService.existsEnabledValue(TYPE_CODE, 1));
        verify(dictCacheService).getDictDataList(TYPE_CODE);
    }

    @Test
    void existsEnabledValueReturnsFalseForMissingOrDisabledDictionaryValue() {
        when(dictCacheService.getDictDataList(TYPE_CODE)).thenReturn(List.of());

        assertFalse(dictLookupService.existsEnabledValue(TYPE_CODE, 0));
        assertThrows(RuntimeException.class, () -> dictLookupService.requireEnabledValue(TYPE_CODE, 0, "登录状态"));
    }

    @Test
    void blankTypeCodeOrValueDoesNotReadTheCache() {
        assertFalse(dictLookupService.existsEnabledValue("", "1"));
        assertFalse(dictLookupService.existsEnabledValue(" ", "1"));
        assertFalse(dictLookupService.existsEnabledValue(TYPE_CODE, null));
        assertFalse(dictLookupService.existsEnabledValue(TYPE_CODE, " "));

        verifyNoInteractions(dictCacheService);
    }

    @Test
    void requireEnabledValueRejectsBlankTypeCodeAndValue() {
        assertThrows(RuntimeException.class, () -> dictLookupService.requireEnabledValue("", 1, "登录状态"));
        assertThrows(RuntimeException.class, () -> dictLookupService.requireEnabledValue(TYPE_CODE, " ", "登录状态"));

        verifyNoInteractions(dictCacheService);
    }

    @Test
    void labelOfDelegatesToCacheService() {
        when(dictCacheService.parseDictDataLabel(TYPE_CODE, "1")).thenReturn("成功");

        assertEquals("成功", dictLookupService.labelOf(TYPE_CODE, 1));
        verify(dictCacheService).parseDictDataLabel(TYPE_CODE, "1");
    }

    @Test
    void valueOfDelegatesToCacheService() {
        when(dictCacheService.parseDictDataValue(TYPE_CODE, "成功")).thenReturn("1");

        assertEquals("1", dictLookupService.valueOf(TYPE_CODE, "成功"));
        verify(dictCacheService).parseDictDataValue(TYPE_CODE, "成功");
    }

    @Test
    void conversionReturnsNullForBlankArgumentsWithoutReadingTheCache() {
        assertNull(dictLookupService.labelOf(TYPE_CODE, " "));
        assertNull(dictLookupService.labelOf("", 1));
        assertNull(dictLookupService.valueOf(TYPE_CODE, ""));
        assertNull(dictLookupService.valueOf("", "成功"));

        verifyNoInteractions(dictCacheService);
    }

    @Test
    void listEnabledDelegatesForValidTypeCode() {
        List<DictDataVO> expected = List.of(dictData("1", "成功", "Success"));
        when(dictCacheService.getDictDataList(TYPE_CODE)).thenReturn(expected);

        assertSame(expected, dictLookupService.listEnabled(TYPE_CODE));
        verify(dictCacheService).getDictDataList(TYPE_CODE);
    }

    @Test
    void listEnabledReturnsEmptyForBlankTypeCodeWithoutReadingTheCache() {
        assertEquals(List.of(), dictLookupService.listEnabled(" "));

        verifyNoInteractions(dictCacheService);
    }

    private static DictDataVO dictData(String value, String labelZhCn, String labelEn) {
        return DictDataVO.builder()
                .value(value)
                .labelZhCn(labelZhCn)
                .labelEn(labelEn)
                .build();
    }
}
