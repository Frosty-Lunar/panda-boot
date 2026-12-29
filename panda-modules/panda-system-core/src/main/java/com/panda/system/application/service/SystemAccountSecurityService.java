package com.panda.system.application.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.panda.common.exception.BusinessException;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.security.auth.SystemAccountAuthenticationChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;

import static com.panda.system.domain.entity.table.SystemUserRoleTableDef.SYSTEM_USER_ROLE;
import static com.panda.system.domain.entity.table.SystemUsersTableDef.SYSTEM_USERS;

/** 数据库版本是账号撤销的持久化屏障，必须与安全变更一起提交。 */
@Service
@RequiredArgsConstructor
public class SystemAccountSecurityService {
    private final SystemUsersMapper usersMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void advanceVersion(Long userId) {
        if (userId == null || !UpdateChain.of(usersMapper)
                .setRaw("auth_version", "auth_version + 1")
                .where(SYSTEM_USERS.ID.eq(userId)).update()) {
            throw new BusinessException("账号不存在，无法撤销认证资格");
        }
        var user = usersMapper.selectOneByQuery(QueryWrapper.create()
                .select(SYSTEM_USERS.ID, SYSTEM_USERS.AUTH_VERSION).where(SYSTEM_USERS.ID.eq(userId)));
        if (user == null || user.getAuthVersion() == null) {
            throw new BusinessException("账号认证版本读取失败");
        }
        eventPublisher.publishEvent(new SystemAccountAuthenticationChangedEvent(userId, user.getAuthVersion()));
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void advanceVersionsForRoles(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        QueryWrapper affectedUsers = QueryWrapper.create().select(SYSTEM_USER_ROLE.USER_ID)
                .from(SYSTEM_USER_ROLE).where(SYSTEM_USER_ROLE.ROLE_ID.in(roleIds));
        UpdateChain.of(usersMapper).setRaw("auth_version", "auth_version + 1")
                .where(SYSTEM_USERS.ID.in(affectedUsers)).update();
    }
}
