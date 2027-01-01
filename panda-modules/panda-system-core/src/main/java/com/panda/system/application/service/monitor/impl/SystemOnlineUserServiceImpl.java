package com.panda.system.application.service.monitor.impl;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.http.useragent.UserAgentUtil;
import com.panda.common.entity.PageParam;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionManager.Terminal;
import com.panda.system.application.service.monitor.SystemOnlineUserService;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.repository.SystemUsersRepository;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserStatsVO;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Sa-Token 登录会话的有界索引投影，不代表浏览器或网络连接当前在线。
 * 认证状态由 Sa-Token 官方会话存储判定，日志只负责观察。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SystemOnlineUserServiceImpl implements SystemOnlineUserService {

    private static final int MAX_FILTER_ACCOUNTS = 500;
    private static final int MAX_SESSION_OFFSET = 100_000;
    /** 一次最多枚举的 Account-Session 数，与分页偏移上限一致。 */
    private static final int MAX_SAMPLED_SESSIONS = 100_000;

    private final SystemSessionManager sessionManager;
    private final SystemUsersRepository systemUsersRepository;
    private final AuthenticationRevocationCoordinator revocationCoordinator;

    @Override
    public PageResult<OnlineUserVO> pageQuery(OnlineUserQueryDTO queryDTO) {
        Integer pageNo = queryDTO.getPageNo();
        Integer pageSize = queryDTO.getPageSize();
        if (pageNo == null || pageNo < 1 || pageNo > PageParam.MAX_PAGE_NO
                || pageSize == null || pageSize < 1 || pageSize > 200) {
            throw new BusinessException("在线会话分页参数不正确");
        }
        Set<Long> accountIds = resolveFilterAccounts(queryDTO);
        if (accountIds != null && accountIds.isEmpty()) {
            return PageResult.empty();
        }
        int offset = Math.toIntExact((long) (pageNo - 1) * pageSize);
        if (offset > MAX_SESSION_OFFSET) {
            throw new BusinessException(400, "在线会话分页偏移超过100000，请缩小查询范围");
        }
        String ip = CharSequenceUtil.trimToNull(queryDTO.getLoginIp());
        var query = queryDTO.getAdvancedQuery();
        boolean filtered = query != null && ((query.groups() != null && !query.groups().isEmpty())
                || (query.sorting() != null && !query.sorting().isEmpty()));
        List<Terminal> terminals = accountIds == null
                ? sessionManager.listAllTerminals(MAX_SAMPLED_SESSIONS)
                : sessionManager.listTerminals(new ArrayList<>(accountIds));
        if (ip != null) {
            terminals = terminals.stream().filter(t -> ip.equals(t.clientIp())).toList();
        }
        long sampledAt = System.currentTimeMillis();
        List<OnlineUserVO> rows = toRows(terminals, sampledAt);
        if (filtered) {
            var filter = OnlineSessionFilter.compile(query);
            rows = rows.stream().filter(filter.matches()).sorted(filter.order()).toList();
        }
        int start = Math.min(offset, rows.size());
        return PageResult.of(new ArrayList<>(rows.subList(start, Math.min(start + pageSize, rows.size()))), (long) rows.size());
    }

    private List<OnlineUserVO> toRows(List<Terminal> terminals, long sampledAt) {
        if (terminals.isEmpty()) {
            return List.of();
        }
        Set<Long> rowIds = terminals.stream().map(Terminal::userId).collect(Collectors.toSet());
        Map<Long, SystemUsers> users = systemUsersRepository.listIdentities(rowIds).stream()
                .collect(Collectors.toMap(SystemUsers::getId, Function.identity()));
        return terminals.stream().map(t -> toOnlineUser(t, users.get(t.userId()), sampledAt)).toList();
    }

    @Override
    public OnlineUserStatsVO getStats() {
        List<Terminal> terminals = sessionManager.listAllTerminals(MAX_SAMPLED_SESSIONS);
        return OnlineUserStatsVO.builder()
                .onlineUserCount(terminals.stream().map(Terminal::userId).distinct().count())
                .onlineTerminalCount((long) terminals.size())
                .sampledAt(localTime(System.currentTimeMillis()))
                .build();
    }

    @Override
    public Boolean revokeSession(String sessionId) {
        return revocationCoordinator.revokeSession(sessionId);
    }

    @Override
    public Boolean revokeAll(Long userId) {
        return revocationCoordinator.revokeAccount(userId);
    }

    private Set<Long> resolveFilterAccounts(OnlineUserQueryDTO query) {
        String username = CharSequenceUtil.trimToNull(query.getUsername());
        String realName = CharSequenceUtil.trimToNull(query.getRealName());
        if (username == null && realName == null) {
            return null;
        }
        List<SystemUsers> users = systemUsersRepository.listIdsByUsernameAndRealName(
                username, realName, MAX_FILTER_ACCOUNTS + 1);
        if (users.size() > MAX_FILTER_ACCOUNTS) {
            throw new BusinessException("匹配账号超过500个，请缩小用户名或真实姓名查询范围");
        }
        return users.stream().map(SystemUsers::getId).collect(Collectors.toSet());
    }

    private OnlineUserVO toOnlineUser(Terminal terminal, SystemUsers user, long sampledAt) {
        String ip = terminal.clientIp();
        String browser = null;
        String os = null;
        if (CharSequenceUtil.isNotBlank(terminal.userAgent())) {
            try {
                var agent = UserAgentUtil.parse(terminal.userAgent());
                browser = agent.getBrowser().getName() + " " + agent.getVersion();
                os = agent.getOs().getName();
            } catch (Exception exception) {
                log.debug("解析在线终端 User-Agent 失败: {}", exception.getClass().getSimpleName());
            }
        }
        long duration = Math.max(0L, (sampledAt - terminal.loginTime()) / 1000L);
        return OnlineUserVO.builder()
                .sessionId(terminal.sessionId()).userId(terminal.userId())
                .username(user != null ? user.getUsername() : terminal.username())
                .realName(user != null ? user.getRealName() : terminal.realName())
                .deviceId(terminal.deviceId())
                .loginIp(ip)
                .loginLocation(CharSequenceUtil.isBlank(ip) ? null
                        : Set.of("127.0.0.1", "localhost", "0:0:0:0:0:0:0:1", "::1").contains(ip)
                        ? "本地" : "未知位置")
                .browser(browser).os(os)
                .loginTime(localTime(terminal.loginTime())).lastSeenAt(localTime(terminal.lastActiveTime()))
                .expiresAt(localTime(terminal.expiresAt())).refreshExpiresAt(localTime(terminal.refreshExpiresAt()))
                .duration(duration).durationFormatted(formatDuration(duration)).build();
    }

    private static LocalDateTime localTime(long epochMillis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }

    private static String formatDuration(long seconds) {
        if (seconds >= 86_400) return seconds / 86_400 + "天" + seconds % 86_400 / 3_600 + "小时";
        if (seconds >= 3_600) return seconds / 3_600 + "小时" + seconds % 3_600 / 60 + "分钟";
        if (seconds >= 60) return seconds / 60 + "分钟";
        return seconds + "秒";
    }
}
