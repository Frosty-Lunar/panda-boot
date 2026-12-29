package com.panda.system.infrastructure.security.session;

import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.security.auth.SystemSessionAccountValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.panda.system.domain.entity.table.SystemRoleTableDef.SYSTEM_ROLE;
import static com.panda.system.domain.entity.table.SystemUserRoleTableDef.SYSTEM_USER_ROLE;
import static com.panda.system.domain.entity.table.SystemUsersTableDef.SYSTEM_USERS;

/** 独立只读事务避免签发所在事务的快照/一级缓存掩盖已提交的账号撤销。 */
@Component
@RequiredArgsConstructor
public class SystemSessionAccountValidatorImpl implements SystemSessionAccountValidator {
    private final SystemUsersMapper usersMapper;
    private final SystemRoleMapper roleMapper;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void validate(long userId, long expectedAuthVersion) {
        SystemUsers user = usersMapper.selectOneByQuery(QueryWrapper.create()
                .select(SYSTEM_USERS.ID, SYSTEM_USERS.STATUS, SYSTEM_USERS.AUTH_VERSION)
                .where(SYSTEM_USERS.ID.eq(userId)));
        if (user == null || !CommonStatusEnum.isEnable(user.getStatus())
                || user.getAuthVersion() == null || user.getAuthVersion() != expectedAuthVersion) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        long enabledRoles = roleMapper.selectCountByQuery(QueryWrapper.create().from(SYSTEM_ROLE)
                .innerJoin(SYSTEM_USER_ROLE).on(SYSTEM_USER_ROLE.ROLE_ID.eq(SYSTEM_ROLE.ID))
                .where(SYSTEM_USER_ROLE.USER_ID.eq(userId))
                .where(SYSTEM_ROLE.STATUS.eq(CommonStatusEnum.ENABLE.getStatus())));
        if (enabledRoles == 0) {
            throw new BusinessException(401, "账号没有可用角色，请重新登录");
        }
    }
}
