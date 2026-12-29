package com.panda.system.infrastructure.security.log;

import com.panda.api.log.LogActor;
import com.panda.api.log.LogActorProvider;
import com.panda.api.log.LogPermissionRecorder;
import com.panda.api.log.LoginLogRecorder;
import com.panda.common.holder.GlobalUserHolder;
import com.panda.system.domain.vo.user.QuerySystemUserVO;
import com.panda.system.application.service.SystemUsersService;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationLogAdapter implements LogActorProvider, LogPermissionRecorder {

    private final LoginLogRecorder loginLogs;
    private final SystemUsersService systemUsersService;

    public AuthenticationLogAdapter(LoginLogRecorder loginLogs, SystemUsersService systemUsersService) {
        this.loginLogs = loginLogs;
        this.systemUsersService = systemUsersService;
    }

    @Override
    public LogActor currentActor() {
        Long userId = GlobalUserHolder.getLoginId();
        if (userId == null) {
            return new LogActor(null, null, null, MDC.get("traceId"));
        }
        QuerySystemUserVO user = systemUsersService.getUserProfile(userId);
        return new LogActor(userId,
                user == null ? null : user.getUsername(),
                user == null ? null : user.getRealName(),
                MDC.get("traceId"));
    }

    @Override
    public void denied(String userId, String username, String realName, String permission,
                       String uri, String method, String clientIp, String userAgent) {
        loginLogs.recordPermissionDenied(userId, username, realName, permission, uri, method, clientIp, userAgent);
    }
}
