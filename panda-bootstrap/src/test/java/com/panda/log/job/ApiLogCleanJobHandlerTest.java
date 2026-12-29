package com.panda.log.job;

import com.panda.log.job.ApiLogCleanJobHandler;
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
class ApiLogCleanJobHandlerTest {

    @Mock
    private SystemLogMaintenanceApi systemLogMaintenanceApi;

    @Test
    void executeParsesStringRetainDaysBeforeCleaningExpiredLogs() {
        ApiLogCleanJobHandler handler = new ApiLogCleanJobHandler(systemLogMaintenanceApi);

        handler.execute(10L, Map.of("retainDays", "30"));

        verify(systemLogMaintenanceApi).cleanExpiredApiLogs(30);
    }

    @Test
    void executeUsesThirtyDayDefaultWhenParamsAreMissing() {
        ApiLogCleanJobHandler handler = new ApiLogCleanJobHandler(systemLogMaintenanceApi);
        SystemJob job = SystemJob.builder().id(10L).build();

        handler.execute(job.getId(), Map.of("unrelated", true));
        handler.execute(job.getId(), Map.of());

        verify(systemLogMaintenanceApi, times(2)).cleanExpiredApiLogs(30);
    }

    @Test
    void executeRejectsInvalidRetainDaysWithoutCleaningLogs() {
        ApiLogCleanJobHandler handler = new ApiLogCleanJobHandler(systemLogMaintenanceApi);

        BusinessException zero = assertThrows(BusinessException.class,
                () -> handler.execute(10L, Map.of("retainDays", 0)));
        BusinessException decimal = assertThrows(BusinessException.class,
                () -> handler.execute(10L, Map.of("retainDays", 30.5)));

        assertEquals("retainDays 必须是1至3650之间的正整数", zero.getMessage());
        assertEquals("retainDays 必须是1至3650之间的正整数", decimal.getMessage());
        verifyNoInteractions(systemLogMaintenanceApi);
    }
}
