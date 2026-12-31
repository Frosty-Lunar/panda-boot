package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemDictItemAssembler;
import com.panda.system.domain.dto.dict.QuerySystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.repository.SystemDictItemRepository;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemDictItemDO;
import com.panda.system.infrastructure.persistence.mapper.SystemDictItemMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemDictItemDOTableDef.SYSTEM_DICT_ITEM_DO;

/**
 * 字典项仓储实现。
 */
@Repository
public class SystemDictItemRepositoryImpl
        extends AbstractRepositoryImpl<SystemDictItem, SystemDictItemDO, SystemDictItemMapper>
        implements SystemDictItemRepository {

    public SystemDictItemRepositoryImpl(SystemDictItemMapper mapper) {
        super(mapper);
    }

    /** 字典项允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> DICT_ITEM_ADVANCED_FIELDS = Map.of(
            "label", new FieldSpec(SYSTEM_DICT_ITEM_DO.LABEL_ZH_CN, FieldType.TEXT),
            "labelZhCn", new FieldSpec(SYSTEM_DICT_ITEM_DO.LABEL_ZH_CN, FieldType.TEXT),
            "labelEn", new FieldSpec(SYSTEM_DICT_ITEM_DO.LABEL_EN, FieldType.TEXT),
            "value", new FieldSpec(SYSTEM_DICT_ITEM_DO.VALUE, FieldType.TEXT),
            "remark", new FieldSpec(SYSTEM_DICT_ITEM_DO.REMARK, FieldType.TEXT),
            "sort", new FieldSpec(SYSTEM_DICT_ITEM_DO.SORT, FieldType.NUMBER),
            "status", new FieldSpec(SYSTEM_DICT_ITEM_DO.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_DICT_ITEM_DO.CREATE_TIME, FieldType.DATETIME)
    );

    @Override
    protected SystemDictItemDO toDO(SystemDictItem entity) {
        return SystemDictItemAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemDictItem toEntity(SystemDictItemDO dataObject) {
        return SystemDictItemAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public long countByTypeIds(Collection<Long> dictTypeIds) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_DICT_ITEM_DO.DICT_TYPE_ID.in(dictTypeIds)));
    }

    @Override
    public boolean existsByDictTypeIdAndValue(Long dictTypeId, String value, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_DICT_ITEM_DO.DICT_TYPE_ID.eq(dictTypeId)
                        .and(SYSTEM_DICT_ITEM_DO.VALUE.eq(value))
                        .and(SYSTEM_DICT_ITEM_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public PageResult<SystemDictItem> page(QuerySystemDictItemDTO query) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_DICT_ITEM_DO.DICT_TYPE_ID.eq(query.getDictTypeId()).when(ObjUtil.isNotEmpty(query.getDictTypeId())))
                .and(SYSTEM_DICT_ITEM_DO.LABEL_ZH_CN.like(query.getLabel())
                        .or(SYSTEM_DICT_ITEM_DO.LABEL_EN.like(query.getLabel()))
                        .when(StrUtil.isNotBlank(query.getLabel())))
                .and(SYSTEM_DICT_ITEM_DO.STATUS.eq(query.getStatus()).when(ObjUtil.isNotEmpty(query.getStatus())))
                .orderBy(SYSTEM_DICT_ITEM_DO.SORT, true)
                .orderBy(SYSTEM_DICT_ITEM_DO.ID, true);
        AdvancedQueryBuilder.apply(queryWrapper, query.getAdvancedQuery(), DICT_ITEM_ADVANCED_FIELDS);
        Page<SystemDictItemDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), queryWrapper);
        List<SystemDictItem> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public List<DictDataVO> listEnabledByTypeCode(String typeCode) {
        return mapper.selectEnabledByTypeCode(typeCode);
    }

    @Override
    public List<DictDataVO> listEnabledByTypeId(Long dictTypeId) {
        return mapper.selectEnabledByTypeId(dictTypeId);
    }

    @Override
    public List<QueryAllSystemDictVO> listAllEnabledWithType() {
        return mapper.selectAllEnabledWithType();
    }

    @Override
    public FindSystemDictItemVO findDetailById(Long id) {
        return mapper.selectDetailById(id);
    }
}
