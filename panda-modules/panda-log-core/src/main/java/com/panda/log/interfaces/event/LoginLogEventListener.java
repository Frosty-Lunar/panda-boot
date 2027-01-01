package com.panda.log.interfaces.event;

import cn.dev33.satoken.listener.SaTokenListener;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.crypto.SecureUtil;
import com.panda.log.application.login.LoginLogAsyncWriter;
import com.panda.log.application.login.LoginLogEvent;
import com.panda.log.application.login.LoginLogEvent.EventType;
import com.panda.security.auth.SystemSessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 观测 Sa-Token 官方登录会话生命周期并写入登录审计。
 * 审计写入失败只记录错误，绝不改变认证状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginLogEventListener implements SaTokenListener {

    private static final Map<String, Object> NO_EXTRA = Map.of();

    private final LoginLogAsyncWriter loginLogAsyncWriter;

    /** 仅记录长会话登录；重新签发短令牌不重复计入登录。 */
    @Override
    public void doLogin(String loginType, Object loginId, String tokenValue, SaLoginParameter loginParameter) {
        if (!SystemSessionManager.REFRESH_LOGIN_TYPE.equals(loginType)) {
            return;
        }
        try {
            Map<String, Object> extra = loginParameter.getTerminalExtraData();
            if (extra == null) {
                extra = NO_EXTRA;
            }
            loginLogAsyncWriter.writeLoginLog(new LoginLogEvent(loginId,
                    string(extra.get(SystemSessionManager.TERMINAL_USERNAME)),
                    string(extra.get(SystemSessionManager.TERMINAL_REAL_NAME)),
                    tokenValue, EventType.LOGIN,
                    string(extra.get(SystemSessionManager.TERMINAL_CLIENT_IP)),
                    string(extra.get(SystemSessionManager.TERMINAL_USER_AGENT)),
                    LocalDateTime.now(), "登录成功"));
        } catch (RuntimeException failure) {
            log.error("登录审计失败: userId={}, 错误={}", loginId, failure.getClass().getSimpleName());
        }
    }

    @Override
    public void doLogout(String loginType, Object loginId, String tokenValue) {
        writeClosure(loginType, loginId, tokenValue, EventType.LOGOUT, "退出登录");
    }

    @Override
    public void doKickout(String loginType, Object loginId, String tokenValue) {
        writeClosure(loginType, loginId, tokenValue, EventType.KICKOUT, "被踢下线");
    }

    @Override
    public void doReplaced(String loginType, Object loginId, String tokenValue) {
        writeClosure(loginType, loginId, tokenValue, EventType.REPLACED, "被顶下线");
    }

    private void writeClosure(String loginType, Object loginId, String tokenValue, EventType eventType, String message) {
        if (!SystemSessionManager.REFRESH_LOGIN_TYPE.equals(loginType)) {
            return;
        }
        try {
            loginLogAsyncWriter.writeLogoutLogByFingerprint(parseUserId(loginId), null,
                    SecureUtil.sha256(tokenValue), eventType, LocalDateTime.now(), message);
        } catch (RuntimeException failure) {
            log.error("退出审计失败: userId={}, 错误={}", loginId, failure.getClass().getSimpleName());
        }
    }

    private static Long parseUserId(Object loginId) {
        try {
            return Long.valueOf(String.valueOf(loginId));
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    // 以下回调与登录审计无关

    @Override
    public void doDisable(String loginType, Object loginId, String service, int level, long disableTime) {
    }

    @Override
    public void doUntieDisable(String loginType, Object loginId, String service) {
    }

    @Override
    public void doOpenSafe(String loginType, String tokenValue, String service, long safeTime) {
    }

    @Override
    public void doCloseSafe(String loginType, String tokenValue, String service) {
    }

    @Override
    public void doCreateSession(String sessionId) {
    }

    @Override
    public void doLogoutSession(String sessionId) {
    }

    @Override
    public void doRenewTimeout(String loginType, Object loginId, String tokenValue, long timeout) {
    }
}
