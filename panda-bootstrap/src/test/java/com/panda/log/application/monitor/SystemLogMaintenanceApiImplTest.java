package com.panda.log.application.monitor;

import com.panda.log.application.monitor.SystemLogMaintenanceApiImpl;
import com.panda.api.log.SystemLogMaintenanceApi;
import com.panda.log.application.monitor.SystemApiLogService;
import com.panda.log.application.monitor.SystemLoginLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemLogMaintenanceApiImplTest {

    @Mock
    private SystemApiLogService systemApiLogService;
    @Mock
    private SystemLoginLogService systemLoginLogService;

    private SystemLogMaintenanceApi newApi() {
        return new SystemLogMaintenanceApiImpl(systemApiLogService, systemLoginLogService);
    }

    @Test
    void cleanExpiredApiLogsDelegatesRetentionAndReturnsDeletedCount() {
        when(systemApiLogService.cleanExpiredLogs(45)).thenReturn(17);

        assertEquals(17, newApi().cleanExpiredApiLogs(45));

        verify(systemApiLogService).cleanExpiredLogs(45);
        verifyNoInteractions(systemLoginLogService);
    }

    @Test
    void cleanExpiredLoginLogsDelegatesRetentionAndReturnsDeletedCount() {
        when(systemLoginLogService.deleteOldLogs(120)).thenReturn(23);

        assertEquals(23, newApi().cleanExpiredLoginLogs(120));

        verify(systemLoginLogService).deleteOldLogs(120);
        verifyNoInteractions(systemApiLogService);
    }

    @Test
    void cleanExpiredApiLogsPropagatesServiceFailure() {
        IllegalStateException failure = new IllegalStateException("api log cleanup failed");
        when(systemApiLogService.cleanExpiredLogs(30)).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> newApi().cleanExpiredApiLogs(30)));
        verifyNoInteractions(systemLoginLogService);
    }

    @Test
    void cleanExpiredLoginLogsPropagatesServiceFailure() {
        IllegalStateException failure = new IllegalStateException("login log cleanup failed");
        when(systemLoginLogService.deleteOldLogs(90)).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> newApi().cleanExpiredLoginLogs(90)));
        verifyNoInteractions(systemApiLogService);
    }
}
