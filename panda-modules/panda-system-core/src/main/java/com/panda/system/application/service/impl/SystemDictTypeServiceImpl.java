package com.panda.system.application.service.impl;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.vo.dict.ExportSystemDictTypeVO;
import com.panda.system.domain.vo.dict.FindSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.system.domain.vo.dict.QuerySystemDictTypeVO;
import com.panda.system.infrastructure.persistence.mapper.SystemDictItemMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemDictTypeMapper;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemDictTypeService;
import com.panda.system.domain.convert.SystemDictTypeConvert;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ExcelUtils;
import com.panda.common.util.ThrowUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static com.panda.system.domain.entity.table.SystemDictItemTableDef.SYSTEM_DICT_ITEM;
import static com.panda.system.domain.entity.table.SystemDictTypeTableDef.SYSTEM_DICT_TYPE;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemDictTypeServiceImpl extends ServiceImpl<SystemDictTypeMapper, SystemDictType> implements SystemDictTypeService {
    /** 字典类型允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> DICT_TYPE_ADVANCED_FIELDS = Map.of(
            "name", new FieldSpec(SYSTEM_DICT_TYPE.NAME_ZH_CN, FieldType.TEXT),
            "nameZhCn", new FieldSpec(SYSTEM_DICT_TYPE.NAME_ZH_CN, FieldType.TEXT),
            "nameEn", new FieldSpec(SYSTEM_DICT_TYPE.NAME_EN, FieldType.TEXT),
            "typeCode", new FieldSpec(SYSTEM_DICT_TYPE.TYPE_CODE, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_DICT_TYPE.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_DICT_TYPE.CREATE_TIME, FieldType.DATETIME),
            "updateTime", new FieldSpec(SYSTEM_DICT_TYPE.UPDATE_TIME, FieldType.DATETIME)
    );

    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemCacheService systemCacheService;
    private final SystemDictItemMapper systemDictItemMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createDictType(AddSystemDictTypeDTO addSystemDictTypeDTO) {
        validateDictTypeNameUnique(null, addSystemDictTypeDTO.getNameZhCn(), addSystemDictTypeDTO.getNameEn());
        validateTypeCodeUnique(null, addSystemDictTypeDTO.getTypeCode());
        SystemDictType dictType = SystemDictTypeConvert.INSTANCE.toEntity(addSystemDictTypeDTO);
        if (dictType.getStatus() == null) {
            dictType.setStatus(CommonStatusEnum.ENABLE.getStatus());
        }
        boolean saved;
        try {
            saved = save(dictType);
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
        SystemDictType dictType = SystemDictTypeConvert.INSTANCE.toEntity(updateSystemDictTypeDTO);
        dictType.setId(id);
        dictType.setTypeCode(existing.getTypeCode());
        boolean updated = updateById(dictType);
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
        boolean removed = removeById(id);
        if (removed) {
            systemCacheInvalidationService.invalidateDictTypeChanged(dictType.getId(), dictType.getTypeCode());
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDictTypes(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemDictType> dictTypes = listByIds(distinctIds);
        ThrowUtil.throwIf(dictTypes.size() != distinctIds.size(), "字典类型不存在！");
        validateDictItemsEmpty(distinctIds);
        boolean removed = removeByIds(distinctIds);
        if (removed) {
            systemCacheInvalidationService.invalidateAllDictCaches();
        }
        return removed;
    }

    @Override
    public PageResult<QuerySystemDictTypeVO> pageDictTypes(QuerySystemDictTypeDTO querySystemDictTypeDTO) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_DICT_TYPE.NAME_ZH_CN.like(querySystemDictTypeDTO.getName())
                        .or(SYSTEM_DICT_TYPE.NAME_EN.like(querySystemDictTypeDTO.getName()))
                        .when(StrUtil.isNotBlank(querySystemDictTypeDTO.getName())))
                .and(SYSTEM_DICT_TYPE.TYPE_CODE.like(querySystemDictTypeDTO.getTypeCode()).when(StrUtil.isNotBlank(querySystemDictTypeDTO.getTypeCode())))
                .and(SYSTEM_DICT_TYPE.STATUS.eq(querySystemDictTypeDTO.getStatus()).when(ObjUtil.isNotEmpty(querySystemDictTypeDTO.getStatus())))
                .orderBy(SYSTEM_DICT_TYPE.ID, true);
        AdvancedQueryBuilder.apply(queryWrapper, querySystemDictTypeDTO.getAdvancedQuery(), DICT_TYPE_ADVANCED_FIELDS);
        Page<SystemDictType> page = page(new Page<>(querySystemDictTypeDTO.getPageNo(), querySystemDictTypeDTO.getPageSize()), queryWrapper);
        List<QuerySystemDictTypeVO> records = page.getRecords().stream().map(SystemDictTypeConvert.INSTANCE::toQueryVO).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public FindSystemDictTypeVO getDictType(Long id) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.DICT_TYPE_INFO, String.valueOf(id),
                () -> SystemDictTypeConvert.INSTANCE.toFindVO(getRequiredDictType(id)),
                CacheConstant.CACHE_TTL_EXTRA_LONG
        );
    }

    @Override
    public List<GetAllSystemDictTypeVO> listDictTypes() {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.DICT_TYPE_LIST_ALL, "all",
                () -> list(QueryWrapper.create().orderBy(SYSTEM_DICT_TYPE.ID, true)).stream().map(SystemDictTypeConvert.INSTANCE::toSimpleVO).toList(),
                CacheConstant.CACHE_TTL_EXTRA_LONG
        );
    }

    @Override
    public void exportExcel(HttpServletResponse response, QuerySystemDictTypeDTO querySystemDictTypeDTO) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_DICT_TYPE.NAME_ZH_CN.like(querySystemDictTypeDTO.getName())
                        .or(SYSTEM_DICT_TYPE.NAME_EN.like(querySystemDictTypeDTO.getName()))
                        .when(StrUtil.isNotBlank(querySystemDictTypeDTO.getName())))
                .and(SYSTEM_DICT_TYPE.TYPE_CODE.like(querySystemDictTypeDTO.getTypeCode()).when(StrUtil.isNotBlank(querySystemDictTypeDTO.getTypeCode())))
                .and(SYSTEM_DICT_TYPE.STATUS.eq(querySystemDictTypeDTO.getStatus()).when(ObjUtil.isNotEmpty(querySystemDictTypeDTO.getStatus())))
                .orderBy(SYSTEM_DICT_TYPE.ID, true)
                .limit(CommonConstant.MAX_EXPORT_ROWS);
        List<ExportSystemDictTypeVO> exportList = list(queryWrapper).stream().map(SystemDictTypeConvert.INSTANCE::toExportVO).toList();
        try {
            ExcelUtils.write(response, "字典类型.xlsx", "字典类型", ExportSystemDictTypeVO.class, exportList);
        } catch (Exception e) {
            log.error("导出字典类型失败", e);
            throw new BusinessException("导出字典类型失败！");
        }
    }

    private SystemDictType getRequiredDictType(Long id) {
        SystemDictType dictType = getById(id);
        ThrowUtil.requireNonNull(dictType, "字典类型不存在！");
        return dictType;
    }

    private void validateDictItemsEmpty(Collection<Long> dictTypeIds) {
        // 必须走字典项自己的 mapper：在字典类型 service 上 count 会默认 FROM system_dict_type，
        // 生成的 SQL 引用不存在的 system_dict_item.dict_type_id 列
        ThrowUtil.throwIf(systemDictItemMapper.selectCountByQuery(
                        QueryWrapper.create().where(SYSTEM_DICT_ITEM.DICT_TYPE_ID.in(dictTypeIds))) > 0,
                "无法删除，该字典类型下存在字典项！");
    }

    private void validateDictTypeNameUnique(Long id, String nameZhCn, String nameEn) {
        if (StrUtil.isNotBlank(nameZhCn)) {
            ThrowUtil.throwIf(exists(SYSTEM_DICT_TYPE.NAME_ZH_CN.eq(nameZhCn).and(SYSTEM_DICT_TYPE.ID.ne(id))), "中文字典类型名称已存在");
        }
        if (StrUtil.isNotBlank(nameEn)) {
            ThrowUtil.throwIf(exists(SYSTEM_DICT_TYPE.NAME_EN.eq(nameEn).and(SYSTEM_DICT_TYPE.ID.ne(id))), "英文字典类型名称已存在");
        }
    }

    private void validateTypeCodeUnique(Long id, String typeCode) {
        if (StrUtil.isBlank(typeCode)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_DICT_TYPE.TYPE_CODE.eq(typeCode).and(SYSTEM_DICT_TYPE.ID.ne(id))), "字典类型编码已存在");
    }

}
