package com.panda.dal.dto.monitor;

import com.panda.log.application.monitor.dto.apilog.ApiLogExportDTO;
import com.panda.log.application.monitor.dto.apilog.ApiLogQueryDTO;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.log.application.monitor.dto.loginlog.LoginLogExportDTO;
import com.panda.log.application.monitor.dto.loginlog.LoginLogQueryDTO;
import com.panda.common.util.ValidationUtils;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MonitorQueryValidationTest {

    @Test
    void apiLogQueryRejectsValuesOutsideDatabaseBackedBounds() {
        ApiLogQueryDTO query = new ApiLogQueryDTO();
        query.setTraceId("x".repeat(65));
        query.setUserId(0L);
        query.setDurationMin(-1L);

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(query));
    }

    @Test
    void apiLogExportRejectsOversizedUrlAndNegativeDuration() {
        ApiLogExportDTO export = new ApiLogExportDTO();
        export.setRequestUrl("/" + "x".repeat(500));
        export.setDurationMax(-1L);

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(export));
    }

    @Test
    void pageParamRejectsPageNumbersBeyondTheSafeOffsetBoundary() {
        OnlineUserQueryDTO query = new OnlineUserQueryDTO();
        query.setPageNo(1_000_001);

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(query));
    }

    @Test
    void onlineUserQueryAcceptsBoundedFiltersAndRejectsOversizedLoginIp() {
        OnlineUserQueryDTO valid = new OnlineUserQueryDTO();
        valid.setUsername("administrator");
        valid.setRealName("管理员");
        valid.setLoginIp("127.0.0.1");
        assertDoesNotThrow(() -> ValidationUtils.validate(valid));

        OnlineUserQueryDTO invalid = new OnlineUserQueryDTO();
        invalid.setLoginIp("1".repeat(51));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(invalid));
    }

    @Test
    void monitorQueriesRejectReversedTimeAndDurationRanges() {
        LocalDateTime now = LocalDateTime.now();

        ApiLogQueryDTO apiQuery = new ApiLogQueryDTO();
        apiQuery.setStartTimeBegin(now);
        apiQuery.setStartTimeEnd(now.minusMinutes(1));
        ApiLogExportDTO apiExport = new ApiLogExportDTO();
        apiExport.setDurationMin(2L);
        apiExport.setDurationMax(1L);
        LoginLogQueryDTO loginQuery = new LoginLogQueryDTO();
        loginQuery.setLoginStartTime(now);
        loginQuery.setLoginEndTime(now.minusMinutes(1));
        LoginLogExportDTO loginExport = new LoginLogExportDTO();
        loginExport.setLoginStartTime(now);
        loginExport.setLoginEndTime(now.minusMinutes(1));

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(apiQuery));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(apiExport));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(loginQuery));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(loginExport));
    }
}
