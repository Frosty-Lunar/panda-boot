package com.panda.common.entity;

import com.panda.common.entity.BatchIdsRequest;
import com.panda.common.constant.CommonConstant;
import com.panda.common.util.ValidationUtils;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BatchIdsRequestTest {

    @Test
    void acceptsAValidBatchRequest() {
        assertDoesNotThrow(() -> ValidationUtils.validate(new BatchIdsRequest(List.of(1L, 2L))));
    }

    @Test
    void rejectsEmptyNullNonPositiveAndOversizedBatches() {
        assertInvalid(new BatchIdsRequest(List.of()));
        assertInvalid(new BatchIdsRequest(Arrays.asList(1L, null)));
        assertInvalid(new BatchIdsRequest(List.of(0L)));

        List<Long> ids = new ArrayList<>();
        for (long id = 1; id <= CommonConstant.MAX_BATCH_OPERATION_SIZE + 1L; id++) {
            ids.add(id);
        }
        assertInvalid(new BatchIdsRequest(ids));
    }

    private static void assertInvalid(BatchIdsRequest request) {
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(request));
    }
}
