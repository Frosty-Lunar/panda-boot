package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemRoleAssembler;
import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.repository.SystemRoleRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemRoleDO;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemRoleDOTableDef.SYSTEM_ROLE_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserRoleDOTableDef.SYSTEM_USER_ROLE_DO;

/**
 * 系统角色仓储实现。
 */
@Repository
public class SystemRoleRepositoryImpl
        extends AbstractRepositoryImpl<SystemRole, SystemRoleDO, SystemRoleMapper>
        implements SystemRoleRepository {

    private static final Map<String, FieldSpec> ROLE_ADVANCED_FIELDS = Map.of(
            "name", new FieldSpec(SYSTEM_ROLE_DO.NAME, FieldType.TEXT),
            "code", new FieldSpec(SYSTEM_ROLE_DO.CODE, FieldType.TEXT),
            "remark", new FieldSpec(SYSTEM_ROLE_DO.REMARK, FieldType.TEXT),
            "sort", new FieldSpec(SYSTEM_ROLE_DO.SORT, FieldType.NUMBER),
            "type", new FieldSpec(SYSTEM_ROLE_DO.TYPE, FieldType.NUMBER),
            "status", new FieldSpec(SYSTEM_ROLE_DO.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_ROLE_DO.CREATE_TIME, FieldType.DATETIME),
            "updateTime", new FieldSpec(SYSTEM_ROLE_DO.UPDATE_TIME, FieldType.DATETIME)
    );

    public SystemRoleRepositoryImpl(SystemRoleMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemRoleDO toDO(SystemRole entity) {
        return SystemRoleAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemRole toEntity(SystemRoleDO dataObject) {
        return SystemRoleAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_ROLE_DO.NAME.eq(name).and(SYSTEM_ROLE_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_ROLE_DO.CODE.eq(code).and(SYSTEM_ROLE_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public PageResult<SystemRole> page(QuerySystemRoleDTO query) {
        QueryWrapper queryWrapper = buildBaseQuery(query);
        AdvancedQueryBuilder.apply(queryWrapper, query.getAdvancedQuery(), ROLE_ADVANCED_FIELDS);
        Page<SystemRoleDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), queryWrapper);
        List<SystemRole> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public List<SystemRole> listForExport(QuerySystemRoleDTO query) {
        return mapper.selectListByQuery(buildBaseQuery(query).limit(CommonConstant.MAX_EXPORT_ROWS))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemRole> listEnabledOrderedBySort() {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_ROLE_DO.STATUS.eq(CommonStatusEnum.ENABLE.getStatus()))
                        .orderBy(SYSTEM_ROLE_DO.SORT, true))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemRole> listByUserId(Long userId) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .select(SYSTEM_ROLE_DO.ALL_COLUMNS)
                        .from(SYSTEM_ROLE_DO)
                        .innerJoin(SYSTEM_USER_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_ROLE_DO.ID))
                        .where(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public long countEnabledByUserId(Long userId) {
        return mapper.selectCountByQuery(QueryWrapper.create().from(SYSTEM_ROLE_DO)
                .innerJoin(SYSTEM_USER_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_ROLE_DO.ID))
                .where(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId))
                .where(SYSTEM_ROLE_DO.STATUS.eq(CommonStatusEnum.ENABLE.getStatus())));
    }

    private QueryWrapper buildBaseQuery(QuerySystemRoleDTO query) {
        QueryWrapper wrapper = QueryWrapper.create()
                .where(SYSTEM_ROLE_DO.NAME.like(query.getName()).when(StrUtil.isNotBlank(query.getName())))
                .and(SYSTEM_ROLE_DO.CODE.like(query.getCode()).when(StrUtil.isNotBlank(query.getCode())))
                .and(SYSTEM_ROLE_DO.STATUS.eq(query.getStatus()).when(ObjUtil.isNotEmpty(query.getStatus())));
        if (query.getCreateTime() != null && query.getCreateTime().length == 2) {
            wrapper.and(SYSTEM_ROLE_DO.CREATE_TIME.between(query.getCreateTime()[0], query.getCreateTime()[1]));
        }
        return wrapper.orderBy(SYSTEM_ROLE_DO.SORT, true);
    }
}
