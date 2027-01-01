package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.system.domain.vo.user.AdvancedFilterField;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemUsersAssembler;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.repository.SystemUsersRepository;
import com.panda.system.domain.vo.user.ExportSystemUserVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemUsersDO;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import static com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemRoleDOTableDef.SYSTEM_ROLE_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserRoleDOTableDef.SYSTEM_USER_ROLE_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUsersDOTableDef.SYSTEM_USERS_DO;

/**
 * 用户仓储实现：用户列表/导入/简单列表/导出/账号认证版本等持久化操作。
 */
@Repository
public class SystemUsersRepositoryImpl
        extends AbstractRepositoryImpl<SystemUsers, SystemUsersDO, SystemUsersMapper>
        implements SystemUsersRepository {

    private static final Map<String, FieldSpec> USER_ADVANCED_FIELDS = Map.of(
            "username", new FieldSpec(SYSTEM_USERS_DO.USERNAME, FieldType.TEXT),
            "realName", new FieldSpec(SYSTEM_USERS_DO.REAL_NAME, FieldType.TEXT),
            "mobile", new FieldSpec(SYSTEM_USERS_DO.MOBILE, FieldType.TEXT),
            "email", new FieldSpec(SYSTEM_USERS_DO.EMAIL, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_USERS_DO.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_USERS_DO.CREATE_TIME, FieldType.DATETIME),
            "loginTime", new FieldSpec(SYSTEM_USERS_DO.LOGIN_TIME, FieldType.DATETIME)
    );

    public SystemUsersRepositoryImpl(SystemUsersMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemUsersDO toDO(SystemUsers entity) {
        return SystemUsersAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemUsers toEntity(SystemUsersDO dataObject) {
        return SystemUsersAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public PageResult<SystemUsers> page(QuerySystemUserDTO query) {
        QueryWrapper wrapper = buildUserQuery(query);
        Page<SystemUsersDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        List<SystemUsers> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public boolean existsByUsername(String username, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_USERS_DO.USERNAME.eq(username).and(SYSTEM_USERS_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsByMobile(String mobile, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_USERS_DO.MOBILE.eq(mobile).and(SYSTEM_USERS_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public boolean existsByEmail(String email, Long excludeId) {
        return mapper.selectCountByQuery(QueryWrapper.create()
                .where(SYSTEM_USERS_DO.EMAIL.eq(email).and(SYSTEM_USERS_DO.ID.ne(excludeId)))) > 0;
    }

    @Override
    public List<SystemUsers> listByUsernames(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return List.of();
        }
        return mapper.selectListByQuery(QueryWrapper.create().where(SYSTEM_USERS_DO.USERNAME.in(usernames)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public SystemUsers findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return toEntity(mapper.selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_USERS_DO.USERNAME.eq(username))));
    }

    @Override
    public List<SystemUsers> listByMobiles(Collection<String> mobiles) {
        if (mobiles == null || mobiles.isEmpty()) {
            return List.of();
        }
        return mapper.selectListByQuery(QueryWrapper.create().where(SYSTEM_USERS_DO.MOBILE.in(mobiles)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemUsers> listByEmails(Collection<String> emails) {
        if (emails == null || emails.isEmpty()) {
            return List.of();
        }
        return mapper.selectListByQuery(QueryWrapper.create().where(SYSTEM_USERS_DO.EMAIL.in(emails)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemUsers> listSimple(String keyword, int limit) {
        QueryWrapper eligibleUserQuery = QueryWrapper.create()
                .select(SYSTEM_USER_ROLE_DO.USER_ID)
                .from(SYSTEM_USER_ROLE_DO)
                .innerJoin(SYSTEM_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_ROLE_DO.ID))
                .where(SYSTEM_ROLE_DO.STATUS.eq(CommonStatusEnum.ENABLE.getStatus()));
        QueryWrapper wrapper = QueryWrapper.create()
                .select(SYSTEM_USERS_DO.ID, SYSTEM_USERS_DO.USERNAME, SYSTEM_USERS_DO.REAL_NAME)
                .where(SYSTEM_USERS_DO.STATUS.eq(CommonStatusEnum.ENABLE.getStatus()))
                .where(SYSTEM_USERS_DO.ID.in(eligibleUserQuery))
                .where(SYSTEM_USERS_DO.USERNAME.like(keyword).or(SYSTEM_USERS_DO.REAL_NAME.like(keyword))
                        .when(StrUtil.isNotBlank(keyword)))
                .orderBy(SYSTEM_USERS_DO.REAL_NAME, true)
                .orderBy(SYSTEM_USERS_DO.USERNAME, true)
                .limit(limit);
        return mapper.selectListByQuery(wrapper).stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemUsers> listIdentities(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectListByQuery(QueryWrapper.create()
                        .select(SYSTEM_USERS_DO.ID, SYSTEM_USERS_DO.USERNAME, SYSTEM_USERS_DO.REAL_NAME)
                        .where(SYSTEM_USERS_DO.ID.in(ids)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemUsers> listIdsByUsernameAndRealName(String username, String realName, int limit) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .select(SYSTEM_USERS_DO.ID)
                        .where(SYSTEM_USERS_DO.USERNAME.like(username).when(StrUtil.isNotBlank(username)))
                        .and(SYSTEM_USERS_DO.REAL_NAME.like(realName).when(StrUtil.isNotBlank(realName)))
                        .limit(limit))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<ExportSystemUserVO> listForExport(QuerySystemUserDTO query) {
        List<ExportSystemUserVO> rows = mapper.selectListByQueryAs(
                buildUserQuery(query).limit(CommonConstant.MAX_EXPORT_ROWS), ExportSystemUserVO.class);
        Map<Long, String> creatorNames = new HashMap<>();
        listIdentities(rows.stream().map(ExportSystemUserVO::getCreator)
                .filter(Objects::nonNull).distinct().toList())
                .forEach(creator -> creatorNames.put(creator.getId(), creator.getRealName()));
        rows.forEach(row -> row.setCreatorName(creatorNames.get(row.getCreator())));
        return rows;
    }

    @Override
    public List<AdvancedFilterField> filterFields() {
        return USER_ADVANCED_FIELDS.entrySet().stream()
                // Map.of 不保证顺序，按字段名排序保证接口输出稳定
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new AdvancedFilterField(entry.getKey(), entry.getValue().type().name()))
                .toList();
    }

    @Override
    public boolean updateSelfProfile(UpdateSystemUserDTO source, String mobile, String email,
                                     String contactAddress, String introduction) {
        return UpdateChain.of(mapper)
                .set(SYSTEM_USERS_DO.REAL_NAME, source.getRealName(), source.getRealName() != null)
                .set(SYSTEM_USERS_DO.MOBILE, mobile, source.getMobile() != null)
                .set(SYSTEM_USERS_DO.EMAIL, email, source.getEmail() != null)
                .set(SYSTEM_USERS_DO.AVATAR, source.getAvatar(), source.getAvatar() != null)
                .set(SYSTEM_USERS_DO.SEX, source.getSex(), source.getSex() != null)
                .set(SYSTEM_USERS_DO.CONTACT_ADDRESS, contactAddress, source.getContactAddress() != null)
                .set(SYSTEM_USERS_DO.INTRODUCTION, introduction, source.getIntroduction() != null)
                .where(SYSTEM_USERS_DO.ID.eq(source.getId()))
                .update();
    }

    private QueryWrapper buildUserQuery(QuerySystemUserDTO query) {
        QueryWrapper wrapper = QueryWrapper.create()
                .select(SYSTEM_USERS_DO.ALL_COLUMNS)
                .from(SYSTEM_USERS_DO)
                .where(SYSTEM_USERS_DO.USERNAME.like(query.getUsername()).when(StrUtil.isNotBlank(query.getUsername())))
                .where(SYSTEM_USERS_DO.REAL_NAME.like(query.getRealName()).when(StrUtil.isNotBlank(query.getRealName())))
                .where(SYSTEM_USERS_DO.MOBILE.like(query.getMobile()).when(StrUtil.isNotBlank(query.getMobile())))
                .where(SYSTEM_USERS_DO.STATUS.eq(query.getStatus()).when(ObjUtil.isNotEmpty(query.getStatus())))
                .where(SYSTEM_USERS_DO.ID.in(QueryWrapper.create()
                        .select(SYSTEM_USER_ROLE_DO.USER_ID).from(SYSTEM_USER_ROLE_DO)
                        .where(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(query.getRoleId())))
                        .when(ObjUtil.isNotEmpty(query.getRoleId())))
                .orderBy(SYSTEM_USERS_DO.UPDATE_TIME, false);
        if (ObjUtil.isNotEmpty(query.getCreateTime())) {
            wrapper.where(SYSTEM_USERS_DO.CREATE_TIME.between(query.getCreateTime()[0], query.getCreateTime()[1]));
        }
        return AdvancedQueryBuilder.apply(wrapper, query.getAdvancedQuery(), USER_ADVANCED_FIELDS);
    }
}
