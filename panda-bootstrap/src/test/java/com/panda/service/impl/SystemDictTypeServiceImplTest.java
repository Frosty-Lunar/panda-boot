package com.panda.service.impl;

import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.impl.SystemDictTypeServiceImpl;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.repository.SystemDictItemRepository;
import com.panda.system.domain.repository.SystemDictTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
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
    private SystemDictTypeRepository systemDictTypeRepository;
    @Mock
    private SystemDictItemRepository systemDictItemRepository;

    private SystemDictTypeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SystemDictTypeServiceImpl(systemCacheInvalidationService, systemCacheService,
                systemDictTypeRepository, systemDictItemRepository);
    }

    @Test
    void failedDictTypeWritesDoNotInvalidateCaches() {
        when(systemDictTypeRepository.findById(1L)).thenReturn(dictType(1L));
        when(systemDictTypeRepository.findByIds(any())).thenReturn(List.of(dictType(1L)));

        assertFalse(service.createDictType(addTypeDto()));
        assertFalse(service.updateDictType(1L, updateTypeDto()));
        assertFalse(service.deleteDictType(1L));
        assertFalse(service.deleteDictTypes(List.of(1L)));

        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void dictTypeWithItemsIsRejectedBeforeDeleteAndCountsViaItemRepository() {
        when(systemDictTypeRepository.findById(1L)).thenReturn(dictType(1L));
        when(systemDictItemRepository.countByTypeIds(any())).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteDictType(1L));

        assertEquals("无法删除，该字典类型下存在字典项！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void duplicateTypeCodeDuringCreateReturnsBusinessErrorWithoutInvalidatingCache() {
        when(systemDictTypeRepository.save(any())).thenThrow(new DuplicateKeyException("duplicate type code"));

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
}
