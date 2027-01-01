package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemConfigAssembler;
import com.panda.system.domain.dto.config.QuerySystemConfigDTO;
import com.panda.system.domain.entity.SystemConfig;
import com.panda.system.domain.repository.SystemConfigRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemConfigDO;
import com.panda.system.infrastructure.persistence.mapper.SystemConfigMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemConfigDOTableDef.SYSTEM_CONFIG_DO;

/**
 * 系统配置仓储实现。
 */
@Repository
public class SystemConfigRepositoryImpl
        extends AbstractRepositoryImpl<SystemConfig, SystemConfigDO, SystemConfigMapper>
        implements SystemConfigRepository {

    private static final Map<String, FieldSpec> CONFIG_ADVANCED_FIELDS = Map.of(
            "configGroup", new FieldSpec(SYSTEM_CONFIG_DO.CONFIG_GROUP, FieldType.TEXT),
            "configKey", new FieldSpec(SYSTEM_CONFIG_DO.CONFIG_KEY, FieldType.TEXT),
            "configValue", new FieldSpec(SYSTEM_CONFIG_DO.CONFIG_VALUE, FieldType.TEXT),
            "description", new FieldSpec(SYSTEM_CONFIG_DO.DESCRIPTION, FieldType.TEXT),
            "createTime", new FieldSpec(SYSTEM_CONFIG_DO.CREATE_TIME, FieldType.DATETIME),
            "updateTime", new FieldSpec(SYSTEM_CONFIG_DO.UPDATE_TIME, FieldType.DATETIME)
    );

    public SystemConfigRepositoryImpl(SystemConfigMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemConfigDO toDO(SystemConfig entity) {
        return SystemConfigAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemConfig toEntity(SystemConfigDO dataObject) {
        return SystemConfigAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public Optional<SystemConfig> findByKey(String key) {
        SystemConfigDO dataObject = mapper.selectOneByQuery(
                QueryWrapper.create().where(SYSTEM_CONFIG_DO.CONFIG_KEY.eq(key)));
        return Optional.ofNullable(dataObject).map(this::toEntity);
    }

    @Override
    public boolean existsByKey(String key) {
        return mapper.selectCountByQuery(
                QueryWrapper.create().where(SYSTEM_CONFIG_DO.CONFIG_KEY.eq(key))) > 0;
    }

    @Override
    public List<String> listGroups() {
        return mapper.selectListByQueryAs(
                QueryWrapper.create()
                        .select(SYSTEM_CONFIG_DO.CONFIG_GROUP)
                        .where(SYSTEM_CONFIG_DO.CONFIG_GROUP.isNotNull())
                        .groupBy(SYSTEM_CONFIG_DO.CONFIG_GROUP)
                        .orderBy(SYSTEM_CONFIG_DO.CONFIG_GROUP, true),
                String.class);
    }

    @Override
    public PageResult<SystemConfig> page(QuerySystemConfigDTO query) {
        QueryWrapper queryWrapper = buildBaseQuery(query);
        AdvancedQueryBuilder.apply(queryWrapper, query.getAdvancedQuery(), CONFIG_ADVANCED_FIELDS);
        Page<SystemConfigDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), queryWrapper);
        List<SystemConfig> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public List<SystemConfig> listForExport(QuerySystemConfigDTO query) {
        return mapper.selectListByQuery(buildBaseQuery(query).limit(CommonConstant.MAX_EXPORT_ROWS))
                .stream().map(this::toEntity).toList();
    }

    private QueryWrapper buildBaseQuery(QuerySystemConfigDTO query) {
        return QueryWrapper.create()
                .where(SYSTEM_CONFIG_DO.CONFIG_GROUP.eq(query.getConfigGroup())
                        .when(StrUtil.isNotBlank(query.getConfigGroup())))
                .and(SYSTEM_CONFIG_DO.CONFIG_KEY.like(query.getConfigKey())
                        .when(StrUtil.isNotBlank(query.getConfigKey())))
                .and(SYSTEM_CONFIG_DO.DESCRIPTION.like(query.getDescription())
                        .when(StrUtil.isNotBlank(query.getDescription())))
                .orderBy(SYSTEM_CONFIG_DO.ID, true);
    }
}
