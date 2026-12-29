package com.panda.system.application.service.monitor.impl;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.http.useragent.UserAgentUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.common.entity.PageParam;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserStatsVO;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserVO;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionStore.SessionRecord;
import com.panda.system.application.service.monitor.SystemOnlineUserService;
import com.panda.system.application.service.SystemAccountSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.panda.system.domain.entity.table.SystemUsersTableDef.SYSTEM_USERS;

/**
 * 有效登录会话的有界索引投影，不代表浏览器或网络连接当前在线。
 * 认证状态由严格会话存储和数据库账号版本共同判定，日志只负责观察。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SystemOnlineUserServiceImpl implements SystemOnlineUserService {

    private static final int MAX_FILTER_ACCOUNTS = 500;

    private final SystemSessionManager sessionManager;
    private final SystemUsersMapper usersMapper;
    private final SystemAccountSecurityService accountSecurityService;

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
        if (offset > 100_000) {
            throw new BusinessException(400, "在线会话分页偏移超过100000，请缩小查询范围");
        }
        var page = sessionManager.querySessions(offset, pageSize, accountIds,
                CharSequenceUtil.trimToNull(queryDTO.getLoginIp()));
        Set<Long> rowIds = page.records().stream().map(SessionRecord::userId).collect(Collectors.toSet());
        Map<Long, SystemUsers> users = rowIds.isEmpty() ? Map.of() : usersMapper.selectListByQuery(
                        QueryWrapper.create().select(SYSTEM_USERS.ID, SYSTEM_USERS.USERNAME, SYSTEM_USERS.REAL_NAME)
                                .where(SYSTEM_USERS.ID.in(rowIds)))
                .stream().collect(Collectors.toMap(SystemUsers::getId, Function.identity()));
        long sampledAt = page.sampledAt();
        List<OnlineUserVO> records = page.records().stream()
                .map(record -> toOnlineUser(record, users.get(record.userId()), sampledAt)).toList();
        return PageResult.of(records, page.total());
    }

    @Override
    public OnlineUserStatsVO getStats() {
        var stats = sessionManager.getStats();
        return OnlineUserStatsVO.builder()
                .onlineUserCount(stats.onlineUserCount())
                .onlineTerminalCount(stats.onlineTerminalCount())
                .sampledAt(localTime(stats.sampledAt()))
                .build();
    }

    @Override
    public Boolean revokeSession(String sessionId) {
        return sessionManager.revokeSession(sessionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean revokeAll(Long userId) {
        // 与凭证签发使用同一持久化屏障；提交后的广播/资源回收失败不能恢复旧资格。
        accountSecurityService.advanceVersion(userId);
        return true;
    }

    private Set<Long> resolveFilterAccounts(OnlineUserQueryDTO query) {
        String username = CharSequenceUtil.trimToNull(query.getUsername());
        String realName = CharSequenceUtil.trimToNull(query.getRealName());
        if (username == null && realName == null) {
            return null;
        }
        List<SystemUsers> users = usersMapper.selectListByQuery(QueryWrapper.create()
                .select(SYSTEM_USERS.ID)
                .where(SYSTEM_USERS.USERNAME.like(username).when(username != null))
                .and(SYSTEM_USERS.REAL_NAME.like(realName).when(realName != null))
                .limit(MAX_FILTER_ACCOUNTS + 1));
        if (users.size() > MAX_FILTER_ACCOUNTS) {
            throw new BusinessException("匹配账号超过500个，请缩小用户名或真实姓名查询范围");
        }
        return users.stream().map(SystemUsers::getId).collect(Collectors.toSet());
    }

    private OnlineUserVO toOnlineUser(SessionRecord record, SystemUsers user, long sampledAt) {
        var metadata = record.metadata();
        String ip = metadata == null ? null : metadata.clientIp();
        String browser = null;
        String os = null;
        if (metadata != null && CharSequenceUtil.isNotBlank(metadata.userAgent())) {
            try {
                var agent = UserAgentUtil.parse(metadata.userAgent());
                browser = agent.getBrowser().getName() + " " + agent.getVersion();
                os = agent.getOs().getName();
            } catch (Exception exception) {
                log.debug("解析在线终端 User-Agent 失败: {}", exception.getClass().getSimpleName());
            }
        }
        long duration = Math.max(0L, (sampledAt - record.createdAt()) / 1000L);
        return OnlineUserVO.builder()
                .sessionId(record.sessionId()).userId(record.userId())
                .username(user != null ? user.getUsername() : metadata == null ? null : metadata.username())
                .realName(user != null ? user.getRealName() : metadata == null ? null : metadata.realName())
                .deviceId(metadata == null ? null : metadata.deviceId())
                .loginIp(ip)
                .loginLocation(CharSequenceUtil.isBlank(ip) ? null
                        : Set.of("127.0.0.1", "localhost", "0:0:0:0:0:0:0:1", "::1").contains(ip)
                        ? "本地" : "未知位置")
                .browser(browser).os(os)
                .loginTime(localTime(record.createdAt())).lastSeenAt(localTime(record.lastSeenAt()))
                .expiresAt(localTime(record.expiresAt())).refreshExpiresAt(localTime(record.refreshExpiresAt()))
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
