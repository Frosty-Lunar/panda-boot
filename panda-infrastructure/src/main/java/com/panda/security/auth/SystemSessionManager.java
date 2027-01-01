package com.panda.security.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.dev33.satoken.stp.parameter.SaLogoutParameter;
import cn.dev33.satoken.stp.parameter.enums.SaReplacedLoginExitMode;
import cn.dev33.satoken.stp.parameter.enums.SaReplacedRange;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.LongPredicate;
import java.util.regex.Pattern;

/** 长短令牌分别由 Sa-Token 管理。长令牌只用于刷新，不能通过系统登录校验。 */
@Component
public class SystemSessionManager {
    public static final String REFRESH_LOGIN_TYPE = "system-refresh";
    public static final String SESSION_ID_REGEX = "[1-9][0-9]{0,18}\\.[a-f0-9]{32}";
    public static final String TERMINAL_USERNAME = "username";
    public static final String TERMINAL_REAL_NAME = "realName";
    public static final String TERMINAL_CLIENT_IP = "clientIp";
    public static final String TERMINAL_USER_AGENT = "userAgent";

    private static final long ACCESS_TIMEOUT_SECONDS = 7200;
    private static final long REFRESH_TIMEOUT_SECONDS = 30 * 24 * 60 * 60L;
    private static final String BROWSER_DEVICE = "browserDevice";
    private static final String LOGIN_TIME = "loginTime";
    private static final String REFRESH_EXPIRES_AT = "refreshExpiresAt";
    private static final Pattern SESSION_ID = Pattern.compile(SESSION_ID_REGEX);
    private static final StpLogic REFRESH = new StpLogic(REFRESH_LOGIN_TYPE);

    public record SessionIdentity(String sessionId, long userId) {}

    public record IssuedTokens(String accessToken, long expiresTime, String refreshToken) {
        @Override
        public String toString() {
            return "IssuedTokens[expiresTime=" + expiresTime + "]";
        }
    }

    public record TerminalMetadata(String deviceId, String username, String realName, String clientIp, String userAgent) {}

    public record Terminal(String sessionId, long userId, String deviceId, String username, String realName,
                           String clientIp, String userAgent, long loginTime, long lastActiveTime, long expiresAt,
                           long refreshExpiresAt) {}

    public IssuedTokens issue(long userId, TerminalMetadata metadata) {
        String sessionId = userId + "." + IdUtil.simpleUUID();
        String deviceId = normalizeDevice(metadata.deviceId());
        var previous = REFRESH.getTerminalListByLoginId(userId);
        String refreshToken = REFRESH.createLoginSession(userId, loginParameter(metadata)
                .setDeviceType(deviceId == null ? sessionId : deviceId)
                .setDeviceId(sessionId)
                .setTimeout(REFRESH_TIMEOUT_SECONDS)
                .setActiveTimeout(-1)
                .setTerminalExtra(BROWSER_DEVICE, deviceId == null ? "" : deviceId));
        // 同设备顶替或达到 Sa-Token 的登录数上限时，短令牌也随长会话失效。
        var access = StpSystem.getStpLogic();
        for (var terminal : previous) {
            if (!REFRESH.isValidToken(terminal.getTokenValue())) {
                access.replaced(userId, terminal.getDeviceId());
            }
        }
        return issueAccess(userId, refreshToken, requireRefreshTerminal(refreshToken));
    }

    public IssuedTokens refresh(String refreshToken, String deviceId, LongPredicate accountAllowed) {
        SaTerminalInfo terminal = requireRefreshTerminal(refreshToken);
        long userId = userIdOf(terminal.getDeviceId());
        if (!Objects.equals(normalizeDevice(deviceId), normalizeDevice(terminal.getExtra(BROWSER_DEVICE)))) {
            throw expired();
        }
        if (!accountAllowed.test(userId)) {
            throw expired();
        }
        return issueAccess(userId, refreshToken, terminal);
    }

    private IssuedTokens issueAccess(long userId, String refreshToken, SaTerminalInfo terminal) {
        long remaining = REFRESH.getTokenTimeout(refreshToken);
        if (remaining <= 0) {
            throw expired();
        }
        String sessionId = terminal.getDeviceId();
        var access = StpSystem.getStpLogic();
        // 另一个请求已换好短令牌时，可以复用；过期的短令牌绝不复活。
        String token = access.getTokenValueByLoginId(userId, sessionId);
        if (!access.isValidToken(token)) {
            token = access.createLoginSession(userId, loginParameter(metadataOf(terminal))
                    .setDeviceType(sessionId)
                    .setDeviceId(normalizeDevice(terminal.getExtra(BROWSER_DEVICE)))
                    .setTimeout(Math.min(ACCESS_TIMEOUT_SECONDS, remaining))
                    .setMaxLoginCount(-1)
                    .setTerminalExtra(LOGIN_TIME, terminal.getCreateTime())
                    .setTerminalExtra(REFRESH_EXPIRES_AT, System.currentTimeMillis() + remaining * 1000L));
        }
        if (!REFRESH.isValidToken(refreshToken)) {
            access.logoutByTokenValue(token);
            throw expired();
        }
        return new IssuedTokens(token, access.getTokenTimeout(token), refreshToken);
    }

    /** 注销当前浏览器的长短会话；返回供 WebSocket 通知使用的非凭证编号。 */
    public String logout(String accessToken) {
        SessionIdentity session = requireActive(accessToken);
        REFRESH.logout(session.userId(), new SaLogoutParameter().setDeviceId(session.sessionId()));
        StpSystem.getStpLogic().logout(session.userId(), session.sessionId());
        return session.sessionId();
    }

    public boolean revokeSession(String sessionId) {
        long userId = userIdOf(sessionId);
        if (userId == 0 || REFRESH.getTerminalListByLoginId(userId).stream()
                .noneMatch(terminal -> sessionId.equals(terminal.getDeviceId()))) {
            return false;
        }
        REFRESH.kickout(userId, new SaLogoutParameter().setDeviceId(sessionId));
        StpSystem.getStpLogic().kickout(userId, sessionId);
        return true;
    }

    public boolean revokeAll(long userId) {
        var access = StpSystem.getStpLogic();
        boolean hasSessions = !REFRESH.getTerminalListByLoginId(userId).isEmpty()
                || !access.getTerminalListByLoginId(userId).isEmpty();
        REFRESH.kickout(userId);
        access.kickout(userId);
        return hasSessions;
    }

    public SessionIdentity requireActive(String accessToken) {
        var terminal = StpSystem.getStpLogic().getTerminalInfoByToken(accessToken);
        if (!isManagedAccessTerminal(terminal)) {
            throw expired();
        }
        return new SessionIdentity(terminal.getDeviceType(), userIdOf(terminal.getDeviceType()));
    }

    public boolean isOnline(long userId, String fingerprint) {
        var access = StpSystem.getStpLogic();
        for (var terminal : REFRESH.getTerminalListByLoginId(userId)) {
            if (fingerprint.equals(SecureUtil.sha256(terminal.getTokenValue()))) {
                return access.isValidToken(access.getTokenValueByLoginId(userId, terminal.getDeviceId()));
            }
        }
        return false;
    }

    public List<Terminal> listTerminals(List<Long> userIds) {
        var access = StpSystem.getStpLogic();
        List<Terminal> result = new ArrayList<>();
        for (long userId : userIds) {
            appendActive(access, userId, access.getTerminalListByLoginId(userId), result);
        }
        return result;
    }

    public List<Terminal> listAllTerminals(int limit) {
        var access = StpSystem.getStpLogic();
        List<Terminal> result = new ArrayList<>();
        for (String sessionId : access.searchSessionId("", 0, limit, false)) {
            SaSession session = access.getSessionBySessionId(sessionId);
            if (session != null) {
                appendActive(access, Long.parseLong(session.getLoginId().toString()), session.terminalListCopy(), result);
            }
        }
        return result;
    }

    private static void appendActive(StpLogic access, long userId, List<SaTerminalInfo> terminals, List<Terminal> result) {
        for (var terminal : terminals) {
            String token = terminal.getTokenValue();
            if (!isManagedAccessTerminal(terminal) || !access.isValidToken(token)) {
                continue;
            }
            long timeout = access.getTokenTimeout(token);
            if (timeout < 0) {
                continue;
            }
            long lastActive = access.getTokenLastActiveTime(token);
            result.add(new Terminal(terminal.getDeviceType(), userId, terminal.getDeviceId(),
                    string(terminal.getExtra(TERMINAL_USERNAME)), string(terminal.getExtra(TERMINAL_REAL_NAME)),
                    string(terminal.getExtra(TERMINAL_CLIENT_IP)), string(terminal.getExtra(TERMINAL_USER_AGENT)),
                    ((Number) terminal.getExtra(LOGIN_TIME)).longValue(),
                    lastActive < 0 ? terminal.getCreateTime() : lastActive,
                    System.currentTimeMillis() + timeout * 1000L,
                    ((Number) terminal.getExtra(REFRESH_EXPIRES_AT)).longValue()));
        }
    }

    private static boolean isManagedAccessTerminal(SaTerminalInfo terminal) {
        return terminal != null && terminal.getExtra(REFRESH_EXPIRES_AT) instanceof Number;
    }

    private static SaLoginParameter loginParameter(TerminalMetadata metadata) {
        return new SaLoginParameter()
                .setIsConcurrent(false)
                .setIsShare(false)
                .setReplacedRange(SaReplacedRange.CURR_DEVICE_TYPE)
                .setReplacedLoginExitMode(SaReplacedLoginExitMode.OLD_DEVICE)
                .setTerminalExtra(TERMINAL_USERNAME, metadata.username())
                .setTerminalExtra(TERMINAL_REAL_NAME, metadata.realName())
                .setTerminalExtra(TERMINAL_CLIENT_IP, metadata.clientIp())
                .setTerminalExtra(TERMINAL_USER_AGENT, metadata.userAgent());
    }

    private static TerminalMetadata metadataOf(SaTerminalInfo terminal) {
        return new TerminalMetadata(normalizeDevice(terminal.getExtra(BROWSER_DEVICE)),
                string(terminal.getExtra(TERMINAL_USERNAME)), string(terminal.getExtra(TERMINAL_REAL_NAME)),
                string(terminal.getExtra(TERMINAL_CLIENT_IP)), string(terminal.getExtra(TERMINAL_USER_AGENT)));
    }

    private static SaTerminalInfo requireRefreshTerminal(String refreshToken) {
        var terminal = REFRESH.getTerminalInfoByToken(refreshToken);
        if (terminal == null) {
            throw expired();
        }
        return terminal;
    }

    private static long userIdOf(String sessionId) {
        if (sessionId == null || !SESSION_ID.matcher(sessionId).matches()) {
            return 0;
        }
        try {
            return Long.parseLong(sessionId, 0, sessionId.indexOf('.'), 10);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static String normalizeDevice(Object value) {
        String device = string(value);
        return device == null || device.isBlank() ? null : device;
    }

    private static String string(Object value) {
        return value == null ? null : value.toString();
    }

    private static NotLoginException expired() {
        return new NotLoginException("登录状态已过期，请重新登录", StpSystem.LOGIN_TYPE, NotLoginException.INVALID_TOKEN);
    }
}
