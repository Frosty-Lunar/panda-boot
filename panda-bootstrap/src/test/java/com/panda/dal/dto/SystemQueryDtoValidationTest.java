package com.panda.dal.dto;

import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import com.panda.job.application.dto.QuerySystemJobLogDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.common.util.ValidationUtils;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SystemQueryDtoValidationTest {

    @Test
    void roleQueryRejectsIncompleteOrNullCreateTimeRanges() {
        QuerySystemRoleDTO singleEndpoint = new QuerySystemRoleDTO();
        singleEndpoint.setCreateTime(new LocalDateTime[]{LocalDateTime.now()});

        QuerySystemRoleDTO nullEndpoint = new QuerySystemRoleDTO();
        nullEndpoint.setCreateTime(new LocalDateTime[]{LocalDateTime.now(), null});
        QuerySystemRoleDTO reversedRange = new QuerySystemRoleDTO();
        reversedRange.setCreateTime(new LocalDateTime[]{LocalDateTime.now(), LocalDateTime.now().minusDays(1)});

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(singleEndpoint));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(nullEndpoint));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(reversedRange));
    }

    @Test
    void userQueryAcceptsAbsentOrCompleteCreateTimeRangeAndRejectsOversizedRange() {
        QuerySystemUserDTO absentRange = new QuerySystemUserDTO();
        QuerySystemUserDTO completeRange = new QuerySystemUserDTO();
        completeRange.setCreateTime(new LocalDateTime[]{LocalDateTime.now().minusDays(1), LocalDateTime.now()});
        QuerySystemUserDTO oversizedRange = new QuerySystemUserDTO();
        oversizedRange.setCreateTime(new LocalDateTime[]{LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1), LocalDateTime.now()});

        assertDoesNotThrow(() -> ValidationUtils.validate(absentRange));
        assertDoesNotThrow(() -> ValidationUtils.validate(completeRange));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(oversizedRange));
    }

    @Test
    void jobLogQueryRejectsReversedTimeRange() {
        LocalDateTime now = LocalDateTime.now();
        QuerySystemJobLogDTO query = new QuerySystemJobLogDTO();
        query.setStartTimeBegin(now);
        query.setStartTimeEnd(now.minusMinutes(1));

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(query));
    }

    @Test
    void dictTypeQueryInheritsPageBoundsValidation() {
        QuerySystemDictTypeDTO query = new QuerySystemDictTypeDTO();
        query.setPageNo(1_000_001);

        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(query));
    }
}
