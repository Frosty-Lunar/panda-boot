package com.panda.common.entity;

import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageParamTest {

    @Test
    void subclassBuilderUsesPaginationDefaults() {
        QuerySystemUserDTO query = QuerySystemUserDTO.builder().build();

        assertEquals(1, query.getPageNo());
        assertEquals(10, query.getPageSize());
    }
}
