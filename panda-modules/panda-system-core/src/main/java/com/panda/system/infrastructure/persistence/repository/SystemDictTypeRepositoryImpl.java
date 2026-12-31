package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemDictTypeAssembler;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.repository.SystemDictTypeRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemDictTypeDO;
import com.panda.system.infrastructure.persistence.mapper.SystemDictTypeMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemDictTypeDOTableDef.SYSTEM_DICT_TYPE_DO;

/**
 * 字典类型仓储实现。
 */
@Repository
public class SystemDictTypeRepositoryImpl
        extends AbstractRepositoryImpl<SystemDictType, SystemDictTypeDO, SystemDictTypeMapper>
        implements SystemDictTypeRepository {

    public SystemDictTypeRepositoryImpl(SystemDictTypeMapper mapper) {
        super(mapper);
    }

    /** 字典类型允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> DICT_TYPE_ADVANCED_FIELDS = Map.of(
            "name", new FieldSpec(SYSTEM_DICT_TYPE_DO.NAME_ZH_CN, FieldType.TEXT),
            "nameZhCn", new FieldSpec(SYSTEM_DICT_TYPE_DO.NAME_ZH_CN, FieldType.TEXT),
            "nameEn", new FieldSpec(SYSTEM_DICT_TYPE_DO.NAME_EN, FieldType.TEXT),
            "typeCode", new FieldSpec(SYSTEM_DICT_TYPE_DO.TYPE_CODE, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_DICT_TYPE_DO.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_DICT_TYPE_DO.CREATE_TIME, FieldType.DATETIME),
            "updateTime", new FieldSpec(SYSTEM_DICT_TYPE_DO.UPDATE_TIME, FieldType.DATETIME)
    );

    @Override
    protected SystemDictTypeDO toDO(SystemDictType entity) {
        return SystemDictTypeAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemDictType toEntity(SystemDictTypeDO dataObject) {
        return SystemDictTypeAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public boolean existsByNameZhCn(String nameZhCn, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_DICT_TYPE_DO.NAME_ZH_CN.eq(nameZhCn).and(SYSTEM_DICT_TYPE_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsByNameEn(String nameEn, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_DICT_TYPE_DO.NAME_EN.eq(nameEn).and(SYSTEM_DICT_TYPE_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsByTypeCode(String typeCode, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_DICT_TYPE_DO.TYPE_CODE.eq(typeCode).and(SYSTEM_DICT_TYPE_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public List<SystemDictType> listAllOrderedById() {
        return mapper.selectListByQuery(QueryWrapper.create().orderBy(SYSTEM_DICT_TYPE_DO.ID, true))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public PageResult<SystemDictType> page(QuerySystemDictTypeDTO query) {
        QueryWrapper queryWrapper = buildBaseQuery(query);
        AdvancedQueryBuilder.apply(queryWrapper, query.getAdvancedQuery(), DICT_TYPE_ADVANCED_FIELDS);
        Page<SystemDictTypeDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), queryWrapper);
        List<SystemDictType> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public List<SystemDictType> listForExport(QuerySystemDictTypeDTO query) {
        QueryWrapper queryWrapper = buildBaseQuery(query).limit(CommonConstant.MAX_EXPORT_ROWS);
        return mapper.selectListByQuery(queryWrapper).stream().map(this::toEntity).toList();
    }

    private QueryWrapper buildBaseQuery(QuerySystemDictTypeDTO query) {
        return QueryWrapper.create()
                .where(SYSTEM_DICT_TYPE_DO.NAME_ZH_CN.like(query.getName())
                        .or(SYSTEM_DICT_TYPE_DO.NAME_EN.like(query.getName()))
                        .when(StrUtil.isNotBlank(query.getName())))
                .and(SYSTEM_DICT_TYPE_DO.TYPE_CODE.like(query.getTypeCode()).when(StrUtil.isNotBlank(query.getTypeCode())))
                .and(SYSTEM_DICT_TYPE_DO.STATUS.eq(query.getStatus()).when(ObjUtil.isNotEmpty(query.getStatus())))
                .orderBy(SYSTEM_DICT_TYPE_DO.ID, true);
    }
}
