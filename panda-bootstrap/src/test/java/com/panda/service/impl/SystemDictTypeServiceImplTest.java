package com.panda.service.impl;

import com.panda.system.application.service.impl.SystemDictTypeServiceImpl;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.infrastructure.persistence.mapper.SystemDictItemMapper;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemDictTypeServiceImplTest {

    @Mock
    private SystemCacheInvalidationService systemCacheInvalidationService;
    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private SystemDictItemMapper systemDictItemMapper;
    @Mock

    private CapturingSystemDictTypeService service;

    @BeforeEach
    void setUp() {
        service = new CapturingSystemDictTypeService(systemCacheInvalidationService, systemCacheService,
                systemDictItemMapper);
        service.storedType = dictType(1L);
        service.saveResult = false;
        service.updateResult = false;
        service.removeResult = false;
        service.batchRemoveResult = false;
    }

    @Test
    void failedDictTypeWritesDoNotInvalidateCaches() {
        assertFalse(service.createDictType(addTypeDto()));
        assertFalse(service.updateDictType(1L, updateTypeDto()));
        assertFalse(service.deleteDictType(1L));
        assertFalse(service.deleteDictTypes(List.of(1L)));

        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void dictTypeWithItemsIsRejectedBeforeDeleteAndCountsViaDictItemMapper() {
        when(systemDictItemMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteDictType(1L));

        assertEquals("无法删除，该字典类型下存在字典项！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void duplicateTypeCodeDuringCreateReturnsBusinessErrorWithoutInvalidatingCache() {
        service.saveFailure = new DuplicateKeyException("duplicate type code");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.createDictType(addTypeDto()));

        assertEquals("字典类型编码已存在", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void dictTypeMutationsAreTransactional() throws Exception {
        assertTransactional("createDictType", AddSystemDictTypeDTO.class);
        assertTransactional("updateDictType", Long.class, UpdateSystemDictTypeDTO.class);
        assertTransactional("deleteDictType", Long.class);
        assertTransactional("deleteDictTypes", List.class);
    }

    private static void assertTransactional(String methodName, Class<?>... parameterTypes) throws Exception {
        Method method = SystemDictTypeServiceImpl.class.getMethod(methodName, parameterTypes);
        Transactional annotation = method.getAnnotation(Transactional.class);
        assertNotNull(annotation);
        assertEquals(Exception.class, annotation.rollbackFor()[0]);
    }

    private static AddSystemDictTypeDTO addTypeDto() {
        return new AddSystemDictTypeDTO("登录状态", "Login status", "login_status",
                CommonStatusEnum.ENABLE.getStatus(), null);
    }

    private static UpdateSystemDictTypeDTO updateTypeDto() {
        return new UpdateSystemDictTypeDTO("登录状态", "Login status", "login_status",
                CommonStatusEnum.ENABLE.getStatus(), null);
    }

    private static SystemDictType dictType(Long id) {
        return SystemDictType.builder().id(id).nameZhCn("登录状态").nameEn("Login status")
                .typeCode("login_status").status(CommonStatusEnum.ENABLE.getStatus()).build();
    }

    private static final class CapturingSystemDictTypeService extends SystemDictTypeServiceImpl {
        private SystemDictType storedType;
        private boolean saveResult = true;
        private boolean updateResult = true;
        private boolean removeResult = true;
        private boolean batchRemoveResult = true;
        private RuntimeException saveFailure;

        private CapturingSystemDictTypeService(SystemCacheInvalidationService systemCacheInvalidationService,
                                               SystemCacheService systemCacheService,
                                               SystemDictItemMapper systemDictItemMapper) {
            super(systemCacheInvalidationService, systemCacheService, systemDictItemMapper);
        }

        @Override
        public SystemDictType getById(Serializable id) {
            return storedType != null && storedType.getId().equals(id) ? storedType : null;
        }

        @Override
        public List<SystemDictType> listByIds(Collection<? extends Serializable> ids) {
            return storedType != null && ids.contains(storedType.getId()) ? List.of(storedType) : List.of();
        }

        @Override
        public boolean exists(QueryCondition queryCondition) {
            return false;
        }

        @Override
        public long count(QueryWrapper queryWrapper) {
            return 0;
        }        @Override
        public boolean save(SystemDictType entity) {
            if (saveFailure != null) {
                throw saveFailure;
            }
            return saveResult;
        }

        @Override
        public boolean updateById(SystemDictType entity) {
            return updateResult;
        }

        @Override
        public boolean removeById(Serializable id) {
            return removeResult;
        }

        @Override
        public boolean removeByIds(Collection<? extends Serializable> ids) {
            return batchRemoveResult;
        }
    }
}
