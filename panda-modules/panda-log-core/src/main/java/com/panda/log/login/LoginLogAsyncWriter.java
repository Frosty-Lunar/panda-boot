package com.panda.log.login;

import cn.dev33.satoken.stp.StpLogic;
import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.panda.api.log.LoginLogRecorder;
import com.panda.api.log.AuditLogEvent;
import com.panda.api.log.LogActor;
import com.panda.api.log.LogEvent;
import com.panda.api.log.LogType;
import com.panda.log.capture.LogFallback;
import com.panda.common.constant.LoginStatusEnum;
import com.panda.common.constant.LoginTypeEnum;
import com.panda.log.store.mysql.MysqlLogStorage;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class LoginLogAsyncWriter implements LoginLogRecorder {
    public static final String TASK_EXECUTOR_BEAN_NAME = "loginLogTaskExecutor";
    private final MysqlLogStorage storage;
    private final PlatformTransactionManager transactionManager;
    private final TaskExecutor taskExecutor;
    private final LogFallback fallback;
    private final SystemSessionManager sessionManager;

    public LoginLogAsyncWriter(MysqlLogStorage storage,
                               PlatformTransactionManager transactionManager,
                               @Qualifier(TASK_EXECUTOR_BEAN_NAME) TaskExecutor taskExecutor,
                               LogFallback fallback, SystemSessionManager sessionManager) {
        this.storage = storage;
        this.transactionManager = transactionManager;
        this.taskExecutor = taskExecutor;
        this.fallback = fallback;
        this.sessionManager = sessionManager;
    }

    public void writeLoginLog(LoginLogEvent event) {
        if (event == null) {
            return;
        }
        var snapshot = buildLoginLog(event);
        runAsyncInNewTransaction(snapshot, () -> {
            try {
                Long userId = parseLoginId(event.getLoginId());
                String fingerprint = fingerprintToken(event.getTokenValue());
                StpLogic logic = StpSystem.getStpLogic();
                if (userId == null || fingerprint == null
                        || !isActiveForUser(userId, event.getTokenValue())) {
                    log.debug("登录审计事件已不对应有效状态化会话，跳过写入: userId={}",
                            event.getLoginId());
                    return;
                }
                List<String> activeFingerprints = fingerprintTokens(listActiveTokens(logic, userId));
                reconcileStaleOpenLoginLogs(userId, activeFingerprints);
                if (activeFingerprints.contains(fingerprint) && storage.hasOpenLoginLog(userId, fingerprint)) {
                    log.debug("共享 Token 已有未关闭登录审计，跳过重复登录记录: userId={}",
                            event.getLoginId());
                    return;
                }
                // Deliberately keep session checks + insert + recheck in this ordered transaction.
                // Publishing this insert to an unrelated queue would race logout/reconciliation.
                storage.writeAll(List.of(snapshot));
                if (!isActiveForUser(userId, event.getTokenValue())) {
                    reconcileStaleOpenLoginLogs(userId,
                            fingerprintTokens(listActiveTokens(logic, userId)));
                }
                log.info("登录日志记录成功: userId={}, ip={}",
                        event.getLoginId(), event.getClientIp());
            } catch (Exception exception) {
                log.error("记录登录日志失败: userId={}, 错误={}",
                        event.getLoginId(), exception.getClass().getSimpleName());
                throw exception;
            }
        });
    }

    @Override
    public void recordLoginFailure(String username, String message, String clientIp, String userAgent) {
        writeLoginFailureLog(username, message, clientIp, userAgent);
    }

    public void writeLoginFailureLog(String username, String message, String clientIp, String userAgent) {
        var snapshot = snapshot(null, username, null, clientIp, userAgent,
                LoginTypeEnum.PASSWORD.getCode(), LoginStatusEnum.FAILURE.getCode(), message, null, LocalDateTime.now());
        runAsyncInNewTransaction(snapshot, () -> {
            try {
                storage.writeAll(List.of(snapshot));
                log.info("登录失败日志记录成功: username={}", username);
            } catch (Exception exception) {
                log.error("记录登录失败日志失败: username={}, 错误={}", username, exception.getClass().getSimpleName());
                throw exception;
            }
        });
    }

    public void writeLogoutLog(LoginLogEvent event) {
        if (event == null) { return; }
        writeLogoutLogByFingerprint(parseLoginId(event.getLoginId()), event.getUsername(),
                fingerprintToken(event.getTokenValue()), event.getEventType(), event.getEventTime(), event.getMessage());
    }

    /** A terminal authority snapshot already contains an irreversible fingerprint, not a raw token. */
    public void writeLogoutLogByFingerprint(Long userId, String username, String fingerprint,
                                           LoginLogEvent.EventType eventType, LocalDateTime eventTime, String message) {
        if (userId == null || CharSequenceUtil.isBlank(fingerprint)) { return; }
        var closure = new java.util.concurrent.atomic.AtomicReference<LogEvent>();
        runAsyncInNewTransaction(closure::get, () -> {
            try {
                var loginLog = storage.findLatestOpenLoginLog(fingerprint).orElse(null);
                if (loginLog == null || !java.util.Objects.equals(userId, loginLog.userId())) {
                    log.debug("未找到对应的开放登录审计记录: userId={}", userId);
                    return;
                }
                LocalDateTime logoutTime = eventTime == null ? LocalDateTime.now() : eventTime;
                // Failed unpublished credentials have no completed audit; never synthesize their fallback closures.
                closure.set(new AuditLogEvent(LogType.OPERATION, logoutTime, new LogActor(userId, username, null, null),
                        "login_session", fingerprint, eventType.name(), "{}"));
                long duration = loginLog.loginTime() == null ? 0L
                        : Math.max(0L, Duration.between(loginLog.loginTime(), logoutTime).getSeconds());
                storage.closeLoginLog(loginLog.id(), logoutTime, duration, message, userId);
                log.info("退出日志记录成功: userId={}, 事件={}, 在线时长={}秒", userId, eventType, duration);
            } catch (Exception exception) {
                log.error("记录退出日志失败: userId={}, 错误={}", userId, exception.getClass().getSimpleName());
                throw exception;
            }
        });
    }

    @Override
    public void recordPermissionDenied(String userId, String username, String realName,
                                       String permission, String requestUri, String requestMethod,
                                       String clientIp, String userAgent) {
        writePermissionDeniedLog(userId, username, realName, permission, requestUri, requestMethod, clientIp, userAgent);
    }

    public void writePermissionDeniedLog(String userId, String username, String realName,
                                         String permission, String requestUri, String requestMethod,
                                         String clientIp, String userAgent) {
        var snapshot = snapshot(parseLoginId(userId), username != null ? username : "unknown",
                realName != null ? realName : "未知用户", clientIp, userAgent,
                LoginTypeEnum.PERMISSION_DENIED.getCode(), LoginStatusEnum.FAILURE.getCode(),
                "权限不足：" + permission + " | 访问：" + requestMethod + " " + requestUri, null, LocalDateTime.now());
        runAsyncInNewTransaction(snapshot, () -> {
            try {
                storage.writeAll(List.of(snapshot));
                log.debug("权限异常日志记录成功: 用户={}, 权限={}", username, permission);
            } catch (Exception exception) {
                log.error("记录权限异常日志失败: userId={}, permission={}, 错误={}",
                        userId, permission, exception.getClass().getSimpleName());
                throw exception;
            }
        });
    }

    private void reconcileStaleOpenLoginLogs(Long userId, List<String> activeFingerprints) {
        storage.reconcileOpenLoginLogs(userId, activeFingerprints, LocalDateTime.now(),
                activeFingerprints.isEmpty() ? "新会话登录，旧悬空会话自动失效" : "系统检测会话已失效，自动清退");
    }


    private void runAsyncInNewTransaction(LogEvent snapshot, Runnable action) {
        runAsyncInNewTransaction(() -> snapshot, action);
    }

    private void runAsyncInNewTransaction(java.util.function.Supplier<LogEvent> snapshot, Runnable action) {
        try {
            taskExecutor.execute(() -> {
                try {
                    TransactionTemplate template = new TransactionTemplate(transactionManager);
                    template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                    template.executeWithoutResult(status -> action.run());
                } catch (RuntimeException failure) {
                    // Catch only after rollback, including CallerRuns backpressure on the authentication thread.
                    fallback(snapshot.get(), "STORAGE_WRITE_FAILED");
                }
            });
        } catch (TaskRejectedException exception) {
            fallback(snapshot.get(), "QUEUE_UNAVAILABLE");
        }
    }

    private void fallback(LogEvent snapshot, String reason) {
        if (snapshot == null) { return; }
        try {
            fallback.write(snapshot, reason);
        } catch (RuntimeException failure) {
            log.error("登录审计降级失败: {}", failure.getClass().getSimpleName());
        }
    }

    private com.panda.api.log.LoginLogEvent buildLoginLog(LoginLogEvent event) {
        return snapshot(parseLoginId(event.getLoginId()), event.getUsername(), event.getRealName(),
                event.getClientIp(), event.getUserAgent(), LoginTypeEnum.PASSWORD.getCode(), LoginStatusEnum.SUCCESS.getCode(),
                event.getMessage() != null ? event.getMessage() : "登录成功", fingerprintToken(event.getTokenValue()), event.getEventTime());
    }

    private com.panda.api.log.LoginLogEvent snapshot(Long userId, String username, String realName,
                                                     String ip, String userAgent, Integer type, Integer status,
                                                     String message, String fingerprint, LocalDateTime loginTime) {
        String browser = null, os = null;
        if (CharSequenceUtil.isNotBlank(userAgent)) {
            try {
                UserAgent ua = UserAgentUtil.parse(userAgent);
                browser = ua.getBrowser().getName() + " " + ua.getVersion();
                os = ua.getOs().getName();
            } catch (Exception exception) {
                log.debug("解析 User-Agent 失败: {}", exception.getMessage());
            }
        }
        return new com.panda.api.log.LoginLogEvent(null, null, null, null, null,
                userId, username, realName, ip, resolveLocation(ip), browser, os,
                CharSequenceUtil.isBlank(userAgent) ? null : userAgent, type, status,
                message, null, fingerprint, loginTime, null, null);
    }

    private String fingerprintToken(String token) {
        return CharSequenceUtil.isBlank(token) ? null : SecureUtil.sha256(token);
    }

    private boolean isActiveForUser(Long userId, String token) {
        try {
            return java.util.Objects.equals(userId, sessionManager.requireActive(token).userId());
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private List<String> listActiveTokens(StpLogic logic, Long userId) {
        List<String> tokens = logic.getTokenValueListByLoginId(userId);
        return tokens == null ? List.of() : tokens.stream().filter(token -> isActiveForUser(userId, token)).distinct().toList();
    }

    private List<String> fingerprintTokens(List<String> tokens) {
        if (tokens == null || tokens.isEmpty()) { return List.of(); }
        return tokens.stream().map(this::fingerprintToken).filter(java.util.Objects::nonNull).distinct().toList();
    }

    private Long parseLoginId(Object id) {
        if (id == null) { return null; }
        try { return Long.valueOf(id.toString()); }
        catch (NumberFormatException ignored) { return null; }
    }

    private String resolveLocation(String ip) {
        return CharSequenceUtil.isBlank(ip) || "127.0.0.1".equals(ip) || "localhost".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)
                ? "本地" : "未知位置";
    }
}
