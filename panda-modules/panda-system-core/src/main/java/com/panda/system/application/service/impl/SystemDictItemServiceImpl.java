package com.panda.system.application.service.impl;

import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ThrowUtil;
import com.panda.system.application.assembler.SystemDictItemAssembler;
import com.panda.system.application.service.DictCacheService;
import com.panda.system.application.service.DictDataVersionService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemDictItemService;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.repository.SystemDictItemRepository;
import com.panda.system.domain.repository.SystemDictTypeRepository;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.vo.dict.QuerySystemDictItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemDictItemServiceImpl implements SystemDictItemService {

    private final DictCacheService dictCacheService;
    private final DictDataVersionService dictDataVersionService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemDictItemRepository systemDictItemRepository;
    private final SystemDictTypeRepository systemDictTypeRepository;

    @Override
    public List<QueryAllSystemDictVO> listAllEnabledDictItems() {
        return dictCacheService.getAllEnabledDictItems();
    }

    @Override
    public List<QueryAllSystemDictVO> listDictItemsByTypeCodes(List<String> typeCodes) {
        return dictCacheService.getDictItemsByTypeCodes(typeCodes);
    }

    @Override
    public Long getDictDataVersion() {
        return dictDataVersionService.current();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createDictItem(AddSystemDictItemDTO addSystemDictItemDTO) {
        SystemDictType dictType = getRequiredEnabledDictType(addSystemDictItemDTO.getDictTypeId());
        validateDictDataValueUnique(null, addSystemDictItemDTO.getDictTypeId(), addSystemDictItemDTO.getValue());
        SystemDictItem systemItem = SystemDictItemAssembler.INSTANCE.toEntity(addSystemDictItemDTO);
        boolean saved;
        try {
            saved = systemDictItemRepository.save(systemItem);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("已经存在该值的字典数据！");
        }
        if (saved) {
            systemCacheInvalidationService.invalidateDictItemCreated(dictType.getId(), dictType.getTypeCode());
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateDictItem(Long id, UpdateSystemDictItemDTO updateSystemDictItemDTO) {
        SystemDictItem existing = getRequiredDictItem(id);
        SystemDictType existingType = getRequiredDictType(existing.getDictTypeId());
        SystemDictType dictType = getRequiredEnabledDictType(updateSystemDictItemDTO.getDictTypeId());
        validateDictDataValueUnique(id, updateSystemDictItemDTO.getDictTypeId(), updateSystemDictItemDTO.getValue());
        SystemDictItem systemItem = SystemDictItemAssembler.INSTANCE.toEntity(updateSystemDictItemDTO);
        systemItem.setId(id);
        boolean updated;
        try {
            updated = systemDictItemRepository.update(systemItem);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("已经存在该值的字典数据！");
        }
        if (updated) {
            systemCacheInvalidationService.invalidateDictItemUpdated(id,
                    existing.getDictTypeId(), existingType.getTypeCode(),
                    dictType.getId(), dictType.getTypeCode());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDictItem(Long id) {
        SystemDictItem dictItem = getRequiredDictItem(id);
        String typeCode = getRequiredDictType(dictItem.getDictTypeId()).getTypeCode();
        boolean removed = systemDictItemRepository.removeById(id);
        if (removed) {
            systemCacheInvalidationService.invalidateDictItemDeleted(id, dictItem.getDictTypeId(), typeCode);
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDictItems(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemDictItem> dictItems = systemDictItemRepository.findByIds(distinctIds);
        ThrowUtil.throwIf(dictItems.size() != distinctIds.size(), "当前字典项不存在！");
        Map<Long, String> typeCodes = getTypeCodes(dictItems);
        boolean removed = systemDictItemRepository.removeByIds(distinctIds);
        if (removed) {
            dictItems.forEach(item -> systemCacheInvalidationService.invalidateDictItemDeleted(
                    item.getId(), item.getDictTypeId(), typeCodes.get(item.getDictTypeId())));
        }
        return removed;
    }

    @Override
    public Boolean refreshDictCache() {
        systemCacheInvalidationService.invalidateAllDictCaches();
        return Boolean.TRUE;
    }

    @Override
    public PageResult<QuerySystemDictItemVO> pageDictItems(QuerySystemDictItemDTO querySystemDictItemDTO) {
        PageResult<SystemDictItem> page = systemDictItemRepository.page(querySystemDictItemDTO);
        Map<Long, String> typeCodes = getTypeCodes(page.getRecords());
        List<QuerySystemDictItemVO> records = page.getRecords().stream()
                .map(item -> toQueryVO(item, typeCodes.get(item.getDictTypeId())))
                .toList();
        return new PageResult<>(records, page.getTotal());
    }

    @Override
    public FindSystemDictItemVO getDictItem(Long id) {
        FindSystemDictItemVO vo = dictCacheService.getDictItemCache(id);
        ThrowUtil.requireNonNull(vo, "当前字典项不存在！");
        return vo;
    }

    private SystemDictItem getRequiredDictItem(Long id) {
        SystemDictItem dictItem = systemDictItemRepository.findById(id);
        ThrowUtil.requireNonNull(dictItem, "当前字典项不存在！");
        return dictItem;
    }

    private SystemDictType getRequiredDictType(Long dictTypeId) {
        SystemDictType dictType = systemDictTypeRepository.findById(dictTypeId);
        ThrowUtil.requireNonNull(dictType, "当前字典类型不存在！");
        return dictType;
    }

    private SystemDictType getRequiredEnabledDictType(Long dictTypeId) {
        SystemDictType dictType = getRequiredDictType(dictTypeId);
        ThrowUtil.throwIf(!CommonStatusEnum.ENABLE.getStatus().equals(dictType.getStatus()), "字典类型不处于开启状态，不允许选择！");
        return dictType;
    }

    private void validateDictDataValueUnique(Long id, Long dictTypeId, String value) {
        ThrowUtil.throwIf(systemDictItemRepository.existsByDictTypeIdAndValue(dictTypeId, value, id), "已经存在该值的字典数据！");
    }

    private Map<Long, String> getTypeCodes(List<SystemDictItem> items) {
        if (items.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> typeIds = items.stream().map(SystemDictItem::getDictTypeId).distinct().toList();
        return systemDictTypeRepository.findByIds(typeIds).stream()
                .collect(Collectors.toMap(SystemDictType::getId, SystemDictType::getTypeCode));
    }

    private QuerySystemDictItemVO toQueryVO(SystemDictItem item, String typeCode) {
        QuerySystemDictItemVO vo = SystemDictItemAssembler.INSTANCE.toQueryVO(item);
        vo.setTypeCode(typeCode);
        return vo;
    }
}
