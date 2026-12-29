package com.panda.common.util;

import com.panda.common.util.CollectionUtils;
import com.panda.common.constant.CommonConstant;
import com.panda.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CollectionUtilsTest {

    @Test
    void normalizeBatchIdsPreservesOrderAndRemovesDuplicates() {
        assertEquals(List.of(3L, 1L, 2L), CollectionUtils.normalizeBatchIds(List.of(3L, 1L, 3L, 2L)));
    }

    @Test
    void normalizeBatchIdsRejectsEmptyNullAndNonPositiveIds() {
        assertBatchFailure(List.of(), "待操作ID不能为空");
        assertBatchFailure(Arrays.asList(1L, null), "待操作ID必须为正整数");
        assertBatchFailure(List.of(0L), "待操作ID必须为正整数");
        assertBatchFailure(List.of(-1L), "待操作ID必须为正整数");
    }

    @Test
    void normalizeBatchIdsRejectsOversizedRequests() {
        List<Long> ids = new ArrayList<>();
        for (long id = 1; id <= CommonConstant.MAX_BATCH_OPERATION_SIZE + 1L; id++) {
            ids.add(id);
        }

        assertBatchFailure(ids, "单次最多操作" + CommonConstant.MAX_BATCH_OPERATION_SIZE + "条记录");
    }

    private static void assertBatchFailure(List<Long> ids, String expectedMessage) {
        BusinessException exception = assertThrows(BusinessException.class, () -> CollectionUtils.normalizeBatchIds(ids));
        assertEquals(expectedMessage, exception.getMessage());
    }
}
