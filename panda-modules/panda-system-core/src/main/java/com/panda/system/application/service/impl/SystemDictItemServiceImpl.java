package com.panda.system.application.service.impl;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.vo.dict.QuerySystemDictItemVO;
import com.panda.system.infrastructure.persistence.mapper.SystemDictItemMapper;
import com.panda.system.application.service.DictCacheService;
import com.panda.system.application.service.DictDataVersionService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemDictItemService;
import com.panda.system.application.service.SystemDictTypeService;
import com.panda.system.domain.convert.SystemDictItemConvert;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ThrowUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.panda.system.domain.entity.table.SystemDictItemTableDef.SYSTEM_DICT_ITEM;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemDictItemServiceImpl extends ServiceImpl<SystemDictItemMapper, SystemDictItem> implements SystemDictItemService {
    /** 字典项允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> DICT_ITEM_ADVANCED_FIELDS = Map.of(
            "label", new FieldSpec(SYSTEM_DICT_ITEM.LABEL_ZH_CN, FieldType.TEXT),
            "labelZhCn", new FieldSpec(SYSTEM_DICT_ITEM.LABEL_ZH_CN, FieldType.TEXT),
            "labelEn", new FieldSpec(SYSTEM_DICT_ITEM.LABEL_EN, FieldType.TEXT),
            "value", new FieldSpec(SYSTEM_DICT_ITEM.VALUE, FieldType.TEXT),
            "remark", new FieldSpec(SYSTEM_DICT_ITEM.REMARK, FieldType.TEXT),
            "sort", new FieldSpec(SYSTEM_DICT_ITEM.SORT, FieldType.NUMBER),
            "status", new FieldSpec(SYSTEM_DICT_ITEM.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_DICT_ITEM.CREATE_TIME, FieldType.DATETIME)
    );

    private final DictCacheService dictCacheService;
    private final DictDataVersionService dictDataVersionService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemDictTypeService systemDictTypeService;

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
        SystemDictItem systemItem = SystemDictItemConvert.INSTANCE.toEntity(addSystemDictItemDTO);
        boolean saved;
        try {
            saved = save(systemItem);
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
        SystemDictItem systemItem = SystemDictItemConvert.INSTANCE.toEntity(updateSystemDictItemDTO);
        systemItem.setId(id);
        boolean updated;
        try {
            updated = updateById(systemItem);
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
        boolean removed = removeById(id);
        if (removed) {
            systemCacheInvalidationService.invalidateDictItemDeleted(id, dictItem.getDictTypeId(), typeCode);
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDictItems(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemDictItem> dictItems = list(QueryWrapper.create().where(SYSTEM_DICT_ITEM.ID.in(distinctIds)));
        ThrowUtil.throwIf(dictItems.size() != distinctIds.size(), "当前字典项不存在！");
        Map<Long, String> typeCodes = getTypeCodes(dictItems);
        boolean removed = removeByIds(distinctIds);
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
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_DICT_ITEM.DICT_TYPE_ID.eq(querySystemDictItemDTO.getDictTypeId()).when(ObjUtil.isNotEmpty(querySystemDictItemDTO.getDictTypeId())))
                .and(SYSTEM_DICT_ITEM.LABEL_ZH_CN.like(querySystemDictItemDTO.getLabel())
                        .or(SYSTEM_DICT_ITEM.LABEL_EN.like(querySystemDictItemDTO.getLabel()))
                        .when(StrUtil.isNotBlank(querySystemDictItemDTO.getLabel())))
                .and(SYSTEM_DICT_ITEM.STATUS.eq(querySystemDictItemDTO.getStatus()).when(ObjUtil.isNotEmpty(querySystemDictItemDTO.getStatus())))
                .orderBy(SYSTEM_DICT_ITEM.SORT, true)
                .orderBy(SYSTEM_DICT_ITEM.ID, true);
        AdvancedQueryBuilder.apply(queryWrapper, querySystemDictItemDTO.getAdvancedQuery(), DICT_ITEM_ADVANCED_FIELDS);
        Page<SystemDictItem> page = page(new Page<>(querySystemDictItemDTO.getPageNo(), querySystemDictItemDTO.getPageSize()), queryWrapper);
        Map<Long, String> typeCodes = getTypeCodes(page.getRecords());
        List<QuerySystemDictItemVO> records = page.getRecords().stream()
                .map(item -> toQueryVO(item, typeCodes.get(item.getDictTypeId())))
                .toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public FindSystemDictItemVO getDictItem(Long id) {
        FindSystemDictItemVO vo = dictCacheService.getDictItemCache(id);
        ThrowUtil.requireNonNull(vo, "当前字典项不存在！");
        return vo;
    }

    private SystemDictItem getRequiredDictItem(Long id) {
        SystemDictItem dictItem = getById(id);
        ThrowUtil.requireNonNull(dictItem, "当前字典项不存在！");
        return dictItem;
    }

    private SystemDictType getRequiredDictType(Long dictTypeId) {
        SystemDictType dictType = systemDictTypeService.getById(dictTypeId);
        ThrowUtil.requireNonNull(dictType, "当前字典类型不存在！");
        return dictType;
    }

    private SystemDictType getRequiredEnabledDictType(Long dictTypeId) {
        SystemDictType dictType = getRequiredDictType(dictTypeId);
        ThrowUtil.throwIf(!CommonStatusEnum.ENABLE.getStatus().equals(dictType.getStatus()), "字典类型不处于开启状态，不允许选择！");
        return dictType;
    }

    private void validateDictDataValueUnique(Long id, Long dictTypeId, String value) {
        ThrowUtil.throwIf(exists(SYSTEM_DICT_ITEM.DICT_TYPE_ID.eq(dictTypeId).and(SYSTEM_DICT_ITEM.VALUE.eq(value)).and(SYSTEM_DICT_ITEM.ID.ne(id))), "已经存在该值的字典数据！");
    }

    private Map<Long, String> getTypeCodes(List<SystemDictItem> items) {
        if (items.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> typeIds = items.stream().map(SystemDictItem::getDictTypeId).distinct().toList();
        return systemDictTypeService.listByIds(typeIds).stream()
                .collect(Collectors.toMap(SystemDictType::getId, SystemDictType::getTypeCode));
    }

    private QuerySystemDictItemVO toQueryVO(SystemDictItem item, String typeCode) {
        QuerySystemDictItemVO vo = SystemDictItemConvert.INSTANCE.toQueryVO(item);
        vo.setTypeCode(typeCode);
        return vo;
    }
}
