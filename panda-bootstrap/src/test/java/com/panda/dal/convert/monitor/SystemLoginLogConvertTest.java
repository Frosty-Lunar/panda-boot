package com.panda.dal.convert.monitor;

import com.panda.system.domain.convert.monitor.SystemLoginLogConvert;
import cn.hutool.extra.spring.SpringUtil;
import com.panda.common.constant.DictTypeConstants;
import com.panda.system.application.service.DictLookupService;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SystemLoginLogConvertTest {

    @Test
    void convertsLoginTypeAndStatusThroughTheDictionaryLookupService() {
        DictLookupService dictLookupService = mock(DictLookupService.class);
        when(dictLookupService.labelOf(DictTypeConstants.LOGIN_TYPE, 1)).thenReturn("用户名密码登录");
        when(dictLookupService.labelOf(DictTypeConstants.LOGIN_STATUS, 0)).thenReturn("失败");

        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            springUtil.when(() -> SpringUtil.getBean(DictLookupService.class)).thenReturn(dictLookupService);

            assertEquals("用户名密码登录", SystemLoginLogConvert.convertLoginType(1));
            assertEquals("失败", SystemLoginLogConvert.convertLoginStatus(0));
        }

        verify(dictLookupService).labelOf(DictTypeConstants.LOGIN_TYPE, 1);
        verify(dictLookupService).labelOf(DictTypeConstants.LOGIN_STATUS, 0);
    }

    @Test
    void returnsUnknownWhenTheDictionaryDoesNotContainTheRequestedLabel() {
        DictLookupService dictLookupService = mock(DictLookupService.class);

        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            springUtil.when(() -> SpringUtil.getBean(DictLookupService.class)).thenReturn(dictLookupService);

            assertEquals("未知", SystemLoginLogConvert.convertLoginType(99));
            assertEquals("未知", SystemLoginLogConvert.convertLoginStatus(99));
        }
    }

    @Test
    void returnsUnknownForNullLoginTypeAndStatusWithoutRequiringSpringContext() {
        assertEquals("未知", SystemLoginLogConvert.convertLoginType(null));
        assertEquals("未知", SystemLoginLogConvert.convertLoginStatus(null));
    }
}
