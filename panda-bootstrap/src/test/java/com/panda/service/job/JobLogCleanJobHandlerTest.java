package com.panda.service.job;

import com.panda.job.application.scheduling.JobLogCleanJobHandler;
import com.panda.common.exception.BusinessException;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.application.service.SystemJobLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class JobLogCleanJobHandlerTest {

    @Mock
    private SystemJobLogService systemJobLogService;

    @Test
    void executeParsesStringRetainDaysBeforeCleaningExpiredLogs() {
        JobLogCleanJobHandler handler = new JobLogCleanJobHandler(systemJobLogService);

        handler.execute(11L, Map.of("retainDays", "90"));

        verify(systemJobLogService).cleanExpiredLogs(90);
    }

    @Test
    void executeFallsBackToDefaultRetentionWithoutParams() {
        JobLogCleanJobHandler handler = new JobLogCleanJobHandler(systemJobLogService);

        handler.execute(11L, Map.of());

        verify(systemJobLogService).cleanExpiredLogs(90);
    }

    @Test
    void executeRejectsInvalidRetainDaysWithoutCleaningLogs() {
        JobLogCleanJobHandler handler = new JobLogCleanJobHandler(systemJobLogService);

        BusinessException invalid = assertThrows(BusinessException.class,
                () -> handler.execute(11L, Map.of("retainDays", 0)));

        assertEquals("retainDays 必须是1至3650之间的正整数", invalid.getMessage());
        verifyNoInteractions(systemJobLogService);
    }
}
