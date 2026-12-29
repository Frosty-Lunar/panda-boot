package com.panda.service.job;

import com.panda.job.infrastructure.scheduling.SystemJobRegistrar;
import com.panda.job.application.service.SystemJobService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SystemJobRegistrarTest {

    @Test
    void enabledRegistrarSynchronizesJobsAtApplicationStartup() {
        SystemJobService systemJobService = mock(SystemJobService.class);
        SystemJobRegistrar registrar = new SystemJobRegistrar(systemJobService);

        assertDoesNotThrow(() -> registrar.run(new DefaultApplicationArguments()));

        verify(systemJobService).syncEnabledJobs();
    }
}
