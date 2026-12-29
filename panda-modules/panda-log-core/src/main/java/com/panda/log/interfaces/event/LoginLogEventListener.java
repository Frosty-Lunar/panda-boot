package com.panda.log.interfaces.event;

import com.panda.log.application.login.LoginLogAsyncWriter;
import com.panda.log.application.login.LoginLogEvent.EventType;
import com.panda.log.application.login.LoginLogEvent;
import com.panda.security.auth.SystemSessionEstablishedEvent;
import com.panda.security.auth.SystemSessionTerminatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.stream.Stream;

/**
 * 观测已完成的系统会话并写入登录审计。
 * 日志写入失败只记录错误，绝不改变认证状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginLogEventListener {

    private final LoginLogAsyncWriter loginLogAsyncWriter;

    // Native doLogin also fires for prepared credentials before the publication barrier.
    // Only the completed-session event below is eligible for a successful login audit.
    @EventListener
    public void onSessionEstablished(SystemSessionEstablishedEvent event) {
        try {
            var metadata = event.metadata();
            loginLogAsyncWriter.writeLoginLog(new LoginLogEvent(event.userId(),
                    metadata.username(), metadata.realName(), event.accessToken(), EventType.LOGIN,
                    metadata.clientIp(), metadata.userAgent(), LocalDateTime.now(), "登录成功"));
        } catch (RuntimeException failure) {
            log.error("已完成会话的登录审计失败: userId={}, 错误={}", event.userId(), failure.getClass().getSimpleName());
        }
    }

    @EventListener
    public void onSessionTerminated(SystemSessionTerminatedEvent event) {
        try {
            var session = event.session();
            LocalDateTime logoutTime = LocalDateTime.now();
            boolean replaced = "REPLACED".equals(event.reason());
            String message = replaced ? "被顶下线" : "会话已撤销";
            EventType eventType = replaced ? EventType.REPLACED : EventType.LOGOUT;
            Stream.of(session.accessFingerprint(), session.previousAccessFingerprint())
                    .filter(value -> value != null && !value.isBlank()).distinct()
                    .forEach(fingerprint -> loginLogAsyncWriter.writeLogoutLogByFingerprint(session.userId(),
                            session.metadata().username(), fingerprint, eventType, logoutTime, message));
        } catch (RuntimeException failure) {
            log.error("已终止会话的退出审计失败: 错误={}", failure.getClass().getSimpleName());
        }
    }
}
