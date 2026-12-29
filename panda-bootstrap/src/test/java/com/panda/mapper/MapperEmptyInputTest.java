package com.panda.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUserNotificationMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUserUiPreferenceMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class MapperEmptyInputTest {
    @Test
    void emptyNotificationIdsNeverBecomeAnUnboundedQueryOrDelete() {
        var mapper = mock(SystemNotificationTargetMapper.class, CALLS_REAL_METHODS);
        assertEquals(0, mapper.deleteByNotificationId(null));
        assertEquals(0, mapper.deleteByNotificationIds(null));
        assertEquals(0, mapper.deleteByNotificationIds(List.of()));
        assertTrue(mapper.selectTargetIds(null).isEmpty());
        assertTrue(mapper.selectByNotificationIds(null).isEmpty());
        assertTrue(mapper.selectByNotificationIds(List.of()).isEmpty());
        verify(mapper, never()).deleteByQuery(any(QueryWrapper.class));
        verify(mapper, never()).selectListByQuery(any(QueryWrapper.class));
    }

    @Test
    void emptyUserIdsNeverDeleteAllNotificationStates() {
        var mapper = mock(SystemUserNotificationMapper.class, CALLS_REAL_METHODS);
        assertEquals(0, mapper.deleteByUserIds(null));
        assertEquals(0, mapper.deleteByUserIds(List.of()));
        verify(mapper, never()).deleteByQuery(any(QueryWrapper.class));
    }

    @Test
    void missingPreferenceUserIdNeverSearchesAllPreferences() {
        var mapper = mock(SystemUserUiPreferenceMapper.class, CALLS_REAL_METHODS);
        assertNull(mapper.findByUserId(null));
        verify(mapper, never()).selectListByQuery(any(QueryWrapper.class));
    }
}
