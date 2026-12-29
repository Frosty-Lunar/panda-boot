package com.panda.log.job;

import com.panda.log.job.LoginLogCleanJobHandler;
import com.panda.api.log.SystemLogMaintenanceApi;
import com.panda.common.exception.BusinessException;
import com.panda.job.domain.entity.SystemJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class LoginLogCleanJobHandlerTest {

    @Mock
    private SystemLogMaintenanceApi systemLogMaintenanceApi;

    @Test
    void executeParsesStringRetainDaysBeforeDeletingOldLogs() {
        LoginLogCleanJobHandler handler = new LoginLogCleanJobHandler(systemLogMaintenanceApi);

        handler.execute(10L, Map.of("retainDays", "30"));

        verify(systemLogMaintenanceApi).cleanExpiredLoginLogs(30);
    }

    @Test
    void executeUsesNinetyDayDefaultWhenParamsAreMissing() {
        LoginLogCleanJobHandler handler = new LoginLogCleanJobHandler(systemLogMaintenanceApi);
        SystemJob job = SystemJob.builder().id(10L).build();

        handler.execute(job.getId(), Map.of("unrelated", true));
        handler.execute(job.getId(), Map.of());

        verify(systemLogMaintenanceApi, times(2)).cleanExpiredLoginLogs(90);
    }

    @Test
    void executeRejectsIllegalOrOutOfRangeRetainDaysWithoutDeletingLogs() {
        LoginLogCleanJobHandler handler = new LoginLogCleanJobHandler(systemLogMaintenanceApi);

        BusinessException text = assertThrows(BusinessException.class,
                () -> handler.execute(10L, Map.of("retainDays", "thirty")));
        BusinessException decimal = assertThrows(BusinessException.class,
                () -> handler.execute(10L, Map.of("retainDays", 30.5)));
        BusinessException outOfRange = assertThrows(BusinessException.class,
                () -> handler.execute(10L, Map.of("retainDays", 3651)));

        assertEquals("retainDays 必须是1至3650之间的正整数", text.getMessage());
        assertEquals("retainDays 必须是1至3650之间的正整数", decimal.getMessage());
        assertEquals("retainDays 必须是1至3650之间的正整数", outOfRange.getMessage());
        verifyNoInteractions(systemLogMaintenanceApi);
    }
}
