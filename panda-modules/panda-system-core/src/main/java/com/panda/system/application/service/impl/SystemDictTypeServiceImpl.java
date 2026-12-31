package com.panda.system.application.service.impl;

import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ExcelUtils;
import com.panda.common.util.ThrowUtil;
import com.panda.system.application.assembler.SystemDictTypeAssembler;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemDictTypeService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.repository.SystemDictItemRepository;
import com.panda.system.domain.repository.SystemDictTypeRepository;
import com.panda.system.domain.vo.dict.ExportSystemDictTypeVO;
import com.panda.system.domain.vo.dict.FindSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.system.domain.vo.dict.QuerySystemDictTypeVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemDictTypeServiceImpl implements SystemDictTypeService {

    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemCacheService systemCacheService;
    private final SystemDictTypeRepository systemDictTypeRepository;
    private final SystemDictItemRepository systemDictItemRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createDictType(AddSystemDictTypeDTO addSystemDictTypeDTO) {
        validateDictTypeNameUnique(null, addSystemDictTypeDTO.getNameZhCn(), addSystemDictTypeDTO.getNameEn());
        validateTypeCodeUnique(null, addSystemDictTypeDTO.getTypeCode());
        SystemDictType dictType = SystemDictTypeAssembler.INSTANCE.toEntity(addSystemDictTypeDTO);
        if (dictType.getStatus() == null) {
            dictType.setStatus(CommonStatusEnum.ENABLE.getStatus());
        }
        boolean saved;
        try {
            saved = systemDictTypeRepository.save(dictType);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("字典类型编码已存在");
        }
        if (saved) {
            systemCacheInvalidationService.invalidateDictTypeChanged(dictType.getId(), dictType.getTypeCode());
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateDictType(Long id, UpdateSystemDictTypeDTO updateSystemDictTypeDTO) {
        SystemDictType existing = getRequiredDictType(id);
        ThrowUtil.throwIf(!StrUtil.equals(existing.getTypeCode(), updateSystemDictTypeDTO.getTypeCode()), "字典类型编码创建后不可修改！");
        validateDictTypeNameUnique(id, updateSystemDictTypeDTO.getNameZhCn(), updateSystemDictTypeDTO.getNameEn());
        SystemDictType dictType = SystemDictTypeAssembler.INSTANCE.toEntity(updateSystemDictTypeDTO);
        dictType.setId(id);
        dictType.setTypeCode(existing.getTypeCode());
        boolean updated = systemDictTypeRepository.update(dictType);
        if (updated) {
            systemCacheInvalidationService.invalidateDictTypeChanged(existing.getId(), existing.getTypeCode());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDictType(Long id) {
        SystemDictType dictType = getRequiredDictType(id);
        validateDictItemsEmpty(List.of(id));
        boolean removed = systemDictTypeRepository.removeById(id);
        if (removed) {
            systemCacheInvalidationService.invalidateDictTypeChanged(dictType.getId(), dictType.getTypeCode());
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDictTypes(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemDictType> dictTypes = systemDictTypeRepository.findByIds(distinctIds);
        ThrowUtil.throwIf(dictTypes.size() != distinctIds.size(), "字典类型不存在！");
        validateDictItemsEmpty(distinctIds);
        boolean removed = systemDictTypeRepository.removeByIds(distinctIds);
        if (removed) {
            systemCacheInvalidationService.invalidateAllDictCaches();
        }
        return removed;
    }

    @Override
    public PageResult<QuerySystemDictTypeVO> pageDictTypes(QuerySystemDictTypeDTO querySystemDictTypeDTO) {
        PageResult<SystemDictType> page = systemDictTypeRepository.page(querySystemDictTypeDTO);
        List<QuerySystemDictTypeVO> records = page.getRecords().stream()
                .map(SystemDictTypeAssembler.INSTANCE::toQueryVO).toList();
        return new PageResult<>(records, page.getTotal());
    }

    @Override
    public FindSystemDictTypeVO getDictType(Long id) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.DICT_TYPE_INFO, String.valueOf(id),
                () -> SystemDictTypeAssembler.INSTANCE.toFindVO(getRequiredDictType(id)),
                CacheConstant.CACHE_TTL_EXTRA_LONG
        );
    }

    @Override
    public List<GetAllSystemDictTypeVO> listDictTypes() {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.DICT_TYPE_LIST_ALL, "all",
                () -> systemDictTypeRepository.listAllOrderedById().stream()
                        .map(SystemDictTypeAssembler.INSTANCE::toSimpleVO).toList(),
                CacheConstant.CACHE_TTL_EXTRA_LONG
        );
    }

    @Override
    public void exportExcel(HttpServletResponse response, QuerySystemDictTypeDTO querySystemDictTypeDTO) {
        List<ExportSystemDictTypeVO> exportList = systemDictTypeRepository.listForExport(querySystemDictTypeDTO).stream()
                .map(SystemDictTypeAssembler.INSTANCE::toExportVO).toList();
        try {
            ExcelUtils.write(response, "字典类型.xlsx", "字典类型", ExportSystemDictTypeVO.class, exportList);
        } catch (Exception e) {
            log.error("导出字典类型失败", e);
            throw new BusinessException("导出字典类型失败！");
        }
    }

    private SystemDictType getRequiredDictType(Long id) {
        SystemDictType dictType = systemDictTypeRepository.findById(id);
        ThrowUtil.requireNonNull(dictType, "字典类型不存在！");
        return dictType;
    }

    private void validateDictItemsEmpty(Collection<Long> dictTypeIds) {
        ThrowUtil.throwIf(systemDictItemRepository.countByTypeIds(dictTypeIds) > 0,
                "无法删除，该字典类型下存在字典项！");
    }

    private void validateDictTypeNameUnique(Long id, String nameZhCn, String nameEn) {
        if (StrUtil.isNotBlank(nameZhCn)) {
            ThrowUtil.throwIf(systemDictTypeRepository.existsByNameZhCn(nameZhCn, id), "中文字典类型名称已存在");
        }
        if (StrUtil.isNotBlank(nameEn)) {
            ThrowUtil.throwIf(systemDictTypeRepository.existsByNameEn(nameEn, id), "英文字典类型名称已存在");
        }
    }

    private void validateTypeCodeUnique(Long id, String typeCode) {
        if (StrUtil.isBlank(typeCode)) {
            return;
        }
        ThrowUtil.throwIf(systemDictTypeRepository.existsByTypeCode(typeCode, id), "字典类型编码已存在");
    }
}
