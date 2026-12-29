package com.panda.service.impl;

import com.panda.system.application.service.impl.SystemDictItemServiceImpl;
import com.panda.common.constant.DictTypeConstants;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.application.service.DictCacheService;
import com.panda.system.application.service.DictDataVersionService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemDictTypeService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemDictItemServiceImplTest {

    @Mock
    private DictCacheService dictCacheService;
    @Mock
    private DictDataVersionService dictDataVersionService;
    @Mock
    private SystemCacheInvalidationService systemCacheInvalidationService;
    @Mock
    private SystemDictTypeService systemDictTypeService;
    @Mock

    private CapturingSystemDictItemService systemDictItemService;

    @BeforeEach
    void setUp() {
        systemDictItemService = new CapturingSystemDictItemService(
                dictCacheService,
                dictDataVersionService,
                systemCacheInvalidationService,
                systemDictTypeService
        );
    }

    @Test
    void listAllEnabledDictItemsDelegatesToTheSharedDictionaryCache() {
        List<QueryAllSystemDictVO> expected = List.of(dictItem(DictTypeConstants.LOGIN_STATUS, "1"));
        when(dictCacheService.getAllEnabledDictItems()).thenReturn(expected);

        assertSame(expected, systemDictItemService.listAllEnabledDictItems());

        verify(dictCacheService).getAllEnabledDictItems();
    }

    @Test
    void listDictItemsByTypeCodesDelegatesTheRequestedTypeCodesToTheSharedDictionaryCache() {
        List<String> typeCodes = List.of(DictTypeConstants.LOGIN_STATUS, DictTypeConstants.LOGIN_TYPE);
        List<QueryAllSystemDictVO> expected = List.of(dictItem(DictTypeConstants.LOGIN_STATUS, "1"));
        when(dictCacheService.getDictItemsByTypeCodes(typeCodes)).thenReturn(expected);

        assertSame(expected, systemDictItemService.listDictItemsByTypeCodes(typeCodes));

        verify(dictCacheService).getDictItemsByTypeCodes(typeCodes);
    }

    @Test
    void failedDictItemWritesDoNotInvalidateCaches() {
        SystemDictType dictType = dictType(1L, DictTypeConstants.LOGIN_STATUS);
        SystemDictItem item = dictItemEntity(7L, 1L, "1");
        systemDictItemService.storedItem = item;
        systemDictItemService.saveResult = false;
        systemDictItemService.updateResult = false;
        systemDictItemService.removeResult = false;
        systemDictItemService.batchRemoveResult = false;
        when(systemDictTypeService.getById(1L)).thenReturn(dictType);
        when(systemDictTypeService.listByIds(List.of(1L))).thenReturn(List.of(dictType));

        assertFalse(systemDictItemService.createDictItem(addItemDto()));
        assertFalse(systemDictItemService.updateDictItem(7L, updateItemDto()));
        assertFalse(systemDictItemService.deleteDictItem(7L));
        assertFalse(systemDictItemService.deleteDictItems(List.of(7L)));

        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void duplicateDictItemValueDuringCreateReturnsBusinessErrorWithoutInvalidatingCache() {
        SystemDictType dictType = dictType(1L, DictTypeConstants.LOGIN_STATUS);
        when(systemDictTypeService.getById(1L)).thenReturn(dictType);
        systemDictItemService.saveFailure = new DuplicateKeyException("duplicate dict item");

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemDictItemService.createDictItem(addItemDto()));

        assertEquals("已经存在该值的字典数据！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void duplicateDictItemValueDuringUpdateReturnsBusinessErrorWithoutInvalidatingCache() {
        SystemDictType dictType = dictType(1L, DictTypeConstants.LOGIN_STATUS);
        systemDictItemService.storedItem = dictItemEntity(7L, 1L, "1");
        when(systemDictTypeService.getById(1L)).thenReturn(dictType);
        systemDictItemService.updateFailure = new DuplicateKeyException("duplicate dict item");

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemDictItemService.updateDictItem(7L, updateItemDto()));

        assertEquals("已经存在该值的字典数据！", exception.getMessage());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void refreshDictCacheUsesTheCentralInvalidationPath() {
        assertTrue(systemDictItemService.refreshDictCache());

        verify(systemCacheInvalidationService).invalidateAllDictCaches();
    }

    private static AddSystemDictItemDTO addItemDto() {
        return new AddSystemDictItemDTO(1L, 1, "开启", "Enabled", "1", null,
                CommonStatusEnum.ENABLE.getStatus(), null, null, null);
    }

    private static UpdateSystemDictItemDTO updateItemDto() {
        return new UpdateSystemDictItemDTO(1L, 1, "开启", "Enabled", "1", null,
                CommonStatusEnum.ENABLE.getStatus(), null, null, null);
    }

    private static SystemDictType dictType(Long id, String typeCode) {
        return SystemDictType.builder().id(id).typeCode(typeCode)
                .status(CommonStatusEnum.ENABLE.getStatus()).build();
    }

    private static SystemDictItem dictItemEntity(Long id, Long typeId, String value) {
        return SystemDictItem.builder().id(id).dictTypeId(typeId).value(value).build();
    }

    private static final class CapturingSystemDictItemService extends SystemDictItemServiceImpl {
        private SystemDictItem storedItem;
        private boolean saveResult = true;
        private boolean updateResult = true;
        private boolean removeResult = true;
        private boolean batchRemoveResult = true;
        private RuntimeException saveFailure;
        private RuntimeException updateFailure;

        private CapturingSystemDictItemService(DictCacheService dictCacheService,
                                               DictDataVersionService dictDataVersionService,
                                               SystemCacheInvalidationService systemCacheInvalidationService,
                                               SystemDictTypeService systemDictTypeService) {
            super(dictCacheService, dictDataVersionService, systemCacheInvalidationService, systemDictTypeService);
        }

        @Override
        public SystemDictItem getById(Serializable id) {
            return storedItem != null && storedItem.getId().equals(id) ? storedItem : null;
        }

        @Override
        public boolean exists(QueryCondition queryCondition) {
            return false;
        }

        @Override
        public boolean save(SystemDictItem entity) {
            if (saveFailure != null) {
                throw saveFailure;
            }
            return saveResult;
        }

        @Override
        public boolean updateById(SystemDictItem entity) {
            if (updateFailure != null) {
                throw updateFailure;
            }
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

        @Override
        public List<SystemDictItem> list(QueryWrapper queryWrapper) {
            return storedItem == null ? List.of() : List.of(storedItem);
        }
    }

    private static QueryAllSystemDictVO dictItem(String typeCode, String value) {
        return QueryAllSystemDictVO.builder()
                .typeCode(typeCode)
                .value(value)
                .build();
    }
}
