package com.panda.log.query.impl;

import com.panda.api.log.*;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.DictTypeConstants;
import com.panda.common.constant.LoginStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.log.domain.dto.monitor.loginlog.LoginLogExportDTO;
import com.panda.log.domain.dto.monitor.loginlog.LoginLogQueryDTO;
import com.panda.log.domain.vo.monitor.loginlog.LoginLogExportVO;
import com.panda.api.log.LoginLogVO;
import com.panda.log.store.mysql.MysqlLogStorage;
import com.panda.log.query.SystemLoginLogService;
import com.panda.common.util.CollectionUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemLoginLogServiceImpl implements SystemLoginLogService, LoginLogQueryApi {
    private static final int MIN_RETENTION_DAYS = 1;
    private static final int MAX_RETENTION_DAYS = 3650;
    private static final String UNKNOWN_LABEL = "未知";

    private final MysqlLogStorage storage;
    private final ObjectProvider<LoginLogEnrichment> enrichmentProvider;


    @Override
    public PageResult<LoginLogVO> pageQuery(LoginLogQueryDTO dto) {
        validateTimeRange(dto.getLoginStartTime(), dto.getLoginEndTime());
        var page = storage.findLoginLogs(new LoginLogQuery(dto.getPageNo(), dto.getPageSize(), dto.getUsername(),
                dto.getRealName(), dto.getLoginIp(), dto.getLoginStatus(), dto.getLoginType(),
                dto.getLoginStartTime(), dto.getLoginEndTime(), null, dto.getAdvancedQuery()));
        return new PageResult<>(page.records().stream().map(this::toLoginLogVO).toList(), page.total());
    }

    @Override
    public LogPage<LoginLogVO> findByUser(Long userId, int pageNo, int pageSize) {
        if (userId == null) {
            throw new BusinessException("用户不能为空");
        }
        var page = storage.findLoginLogs(new LoginLogQuery(pageNo, pageSize, null, null, null,
                null, null, null, null, userId));
        return new LogPage<>(page.records().stream().map(this::toLoginLogVO).toList(), page.total());
    }

    @Override
    public List<LoginLogExportVO> exportLoginLogs(LoginLogExportDTO dto) {
        validateTimeRange(dto.getLoginStartTime(), dto.getLoginEndTime());
        List<LoginLogEvent> records = storage.exportLoginLogs(new LoginLogQuery(1, CommonConstant.MAX_EXPORT_ROWS,
                dto.getUsername(), dto.getRealName(), dto.getLoginIp(), dto.getLoginStatus(),
                dto.getLoginType(), dto.getLoginStartTime(), dto.getLoginEndTime(), null), CommonConstant.MAX_EXPORT_ROWS);
        var index = new AtomicInteger(1);
        return records.stream().map(record -> {
            var vo = LogViewMapping.toLoginLogExportVO(record);
            vo.setIndex(index.getAndIncrement());
            vo.setLoginTypeText(dictLabel(DictTypeConstants.LOGIN_TYPE, vo.getLoginType()));
            vo.setLoginStatusText(dictLabel(DictTypeConstants.LOGIN_STATUS, vo.getLoginStatus()));
            var duration = resolveDuration(vo.getLoginTime(), vo.getLogoutTime(), vo.getDuration());
            vo.setDuration(duration);
            vo.setDurationFormatted(formatDuration(duration));
            return vo;
        }).toList();
    }

    @Override
    public int deleteOldLogs(int days) { return deleteOldLogs(days, LocalDateTime.now()); }

    int deleteOldLogs(int days, LocalDateTime now) {
        if (days < MIN_RETENTION_DAYS || days > MAX_RETENTION_DAYS) {
            throw new BusinessException("登录日志保留天数必须在" + MIN_RETENTION_DAYS + "至" + MAX_RETENTION_DAYS + "天之间");
        }
        int count = storage.cleanLoginLogs(now.minusDays(days));
        if (count > 0) { log.info("删除{}天前的登录日志成功，共删除{}条记录", days, count); }
        return count;
    }

    @Override
    public LoginLogVO getLoginLogById(Long id) { return storage.findLoginLog(id).map(this::toLoginLogVO).orElse(null); }

    @Override
    public boolean deleteLoginLog(Long id) {
        var log = storage.findLoginLog(id);
        if (log.isEmpty()) { return false; }
        validateDeletable(log.get());
        return storage.deleteLoginLogs(List.of(id));
    }

    @Override
    public boolean deleteLoginLogs(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<LoginLogEvent> records = storage.findLoginLogsByIds(distinctIds);
        if (records.size() != distinctIds.size()) { throw new BusinessException("部分登录日志不存在或已被删除"); }
        records.forEach(this::validateDeletable);
        return storage.deleteLoginLogs(distinctIds);
    }

    private LoginLogVO toLoginLogVO(LoginLogEvent record) {
        var vo = LogViewMapping.toLoginLogVO(record);
        var online = isLogOnline(record);
        vo.setOnline(online);
        var duration = resolveVisibleDuration(vo, online);
        vo.setDuration(duration);
        vo.setDurationFormatted(formatDuration(duration));
        return vo;
    }

    /** 在线会话按「当前时刻」实时折算时长；已下线的用落库时长或登出时间回推。 */
    private long resolveVisibleDuration(LoginLogVO vo, boolean online) {
        if (online && vo.getLoginTime() != null) {
            return Math.max(0, Duration.between(vo.getLoginTime(), LocalDateTime.now()).getSeconds());
        }
        return resolveDuration(vo.getLoginTime(), vo.getLogoutTime(), vo.getDuration());
    }

    private boolean isLogOnline(LoginLogEvent record) {
        LoginLogEnrichment enrichment = enrichmentProvider.getIfAvailable();
        return record.logoutTime() == null && LoginStatusEnum.SUCCESS.getCode().equals(record.loginStatus())
                && enrichment != null && enrichment.isTokenOnline(record.userId(), record.tokenFingerprint());
    }

    private void validateDeletable(LoginLogEvent record) {
        if (isLogOnline(record)) { throw new BusinessException("在线登录日志不能删除，请先强制下线或退出后再删除"); }
    }

    private void validateTimeRange(LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null && start.isAfter(end)) { throw new BusinessException("登录开始时间不能晚于登录结束时间"); }
    }

    private long resolveDuration(LocalDateTime loginTime, LocalDateTime logoutTime, Long duration) {
        if (duration != null && duration > 0) { return duration; }
        if (loginTime == null || logoutTime == null) { return 0L; }
        return Math.max(0, Duration.between(loginTime, logoutTime).getSeconds());
    }

    private String dictLabel(String type, Object value) {
        if (value == null) {
            return UNKNOWN_LABEL;
        }
        var enrichment = enrichmentProvider.getIfAvailable();
        var text = enrichment == null ? null : enrichment.labelOf(type, value);
        return text == null || text.isBlank() ? UNKNOWN_LABEL : text;
    }

    private static String formatDuration(Long duration) {
        if (duration == null || duration <= 0) { return "0秒"; }
        long hours = duration / 3600, minutes = duration % 3600 / 60, seconds = duration % 60;
        return String.join("",
                hours > 0 ? hours + "小时" : "",
                minutes > 0 ? minutes + "分钟" : "",
                seconds > 0 ? seconds + "秒" : "");
    }
}
