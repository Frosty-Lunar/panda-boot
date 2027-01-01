package com.panda.file.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.file.application.assembler.SystemOssConfigAssembler;
import com.panda.file.domain.dto.oss.QuerySystemOssConfigDTO;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.domain.repository.SystemOssConfigRepository;
import com.panda.file.infrastructure.persistence.dataobject.SystemOssConfigDO;
import com.panda.file.infrastructure.persistence.mapper.SystemOssConfigMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.panda.file.infrastructure.persistence.dataobject.table.SystemOssConfigDOTableDef.SYSTEM_OSS_CONFIG_DO;

/**
 * 系统存储配置仓储实现。
 */
@Repository
public class SystemOssConfigRepositoryImpl
        extends AbstractRepositoryImpl<SystemOssConfig, SystemOssConfigDO, SystemOssConfigMapper>
        implements SystemOssConfigRepository {

    private static final int STATUS_ENABLED = 0;

    /** 存储配置允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> OSS_CONFIG_ADVANCED_FIELDS = Map.of(
            "name", new FieldSpec(SYSTEM_OSS_CONFIG_DO.NAME, FieldType.TEXT),
            "storageType", new FieldSpec(SYSTEM_OSS_CONFIG_DO.STORAGE_TYPE, FieldType.TEXT),
            "endpoint", new FieldSpec(SYSTEM_OSS_CONFIG_DO.ENDPOINT, FieldType.TEXT),
            "bucketName", new FieldSpec(SYSTEM_OSS_CONFIG_DO.BUCKET_NAME, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_OSS_CONFIG_DO.STATUS, FieldType.NUMBER),
            "active", new FieldSpec(SYSTEM_OSS_CONFIG_DO.ACTIVE, FieldType.NUMBER),
            "healthStatus", new FieldSpec(SYSTEM_OSS_CONFIG_DO.HEALTH_STATUS, FieldType.NUMBER),
            "lastCheckTime", new FieldSpec(SYSTEM_OSS_CONFIG_DO.LAST_CHECK_TIME, FieldType.DATETIME)
    );

    public SystemOssConfigRepositoryImpl(SystemOssConfigMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemOssConfigDO toDO(SystemOssConfig entity) {
        return SystemOssConfigAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemOssConfig toEntity(SystemOssConfigDO dataObject) {
        return SystemOssConfigAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public PageResult<SystemOssConfig> page(QuerySystemOssConfigDTO query) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_OSS_CONFIG_DO.NAME.like(query.getName()).when(StrUtil.isNotBlank(query.getName())))
                .and(SYSTEM_OSS_CONFIG_DO.ENDPOINT.like(query.getEndpoint()).when(StrUtil.isNotBlank(query.getEndpoint())))
                .and(SYSTEM_OSS_CONFIG_DO.BUCKET_NAME.like(query.getBucketName()).when(StrUtil.isNotBlank(query.getBucketName())))
                .and(SYSTEM_OSS_CONFIG_DO.STATUS.eq(query.getStatus()).when(ObjUtil.isNotEmpty(query.getStatus())))
                .and(SYSTEM_OSS_CONFIG_DO.HEALTH_STATUS.eq(query.getHealthStatus()).when(ObjUtil.isNotEmpty(query.getHealthStatus())))
                .orderBy(SYSTEM_OSS_CONFIG_DO.PRIORITY, true)
                .orderBy(SYSTEM_OSS_CONFIG_DO.ID, true);
        AdvancedQueryBuilder.apply(queryWrapper, query.getAdvancedQuery(), OSS_CONFIG_ADVANCED_FIELDS);
        Page<SystemOssConfigDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), queryWrapper);
        List<SystemOssConfig> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_OSS_CONFIG_DO.NAME.eq(name));
        if (excludeId != null) {
            queryWrapper.and(SYSTEM_OSS_CONFIG_DO.ID.ne(excludeId));
        }
        return mapper.selectCountByQuery(queryWrapper) > 0;
    }

    @Override
    public SystemOssConfig findActive() {
        return toEntity(mapper.selectActive());
    }

    @Override
    public SystemOssConfig findActiveForUpdate() {
        return toEntity(mapper.selectActiveForUpdate());
    }

    @Override
    public SystemOssConfig findByIdForUpdate(Long id) {
        return toEntity(mapper.selectByIdForUpdate(id));
    }

    @Override
    public int updateActive(Long id, boolean active) {
        return mapper.updateActive(id, active);
    }

    @Override
    public int updateConfiguration(SystemOssConfig config) {
        return mapper.updateConfiguration(toDO(config));
    }

    @Override
    public int markHealthSuccess(Long id, LocalDateTime checkTime, Integer healthAvailable) {
        return mapper.markHealthSuccess(id, checkTime, healthAvailable);
    }

    @Override
    public int markHealthFailure(Long id, LocalDateTime checkTime, Integer healthUnavailable, String errorMessage) {
        return mapper.markHealthFailure(id, checkTime, healthUnavailable, errorMessage);
    }

    @Override
    public List<SystemOssConfig> listEnabledConfigs() {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_OSS_CONFIG_DO.STATUS.eq(STATUS_ENABLED))
                        .orderBy(SYSTEM_OSS_CONFIG_DO.ACTIVE, false)
                        .orderBy(SYSTEM_OSS_CONFIG_DO.PRIORITY, true)
                        .orderBy(SYSTEM_OSS_CONFIG_DO.ID, true))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemOssConfig> listAllConfigs() {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .orderBy(SYSTEM_OSS_CONFIG_DO.ACTIVE, false)
                        .orderBy(SYSTEM_OSS_CONFIG_DO.PRIORITY, true)
                        .orderBy(SYSTEM_OSS_CONFIG_DO.ID, true))
                .stream().map(this::toEntity).toList();
    }
}
