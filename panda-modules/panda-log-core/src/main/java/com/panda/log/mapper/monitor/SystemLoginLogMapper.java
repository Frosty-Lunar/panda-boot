package com.panda.log.mapper.monitor;

import com.panda.log.domain.entity.monitor.SystemLoginLog;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

import static com.panda.log.domain.entity.monitor.table.SystemLoginLogTableDef.SYSTEM_LOGIN_LOG;

/**
 * 系统登录日志 Mapper 接口。
 */
@Mapper
public interface SystemLoginLogMapper extends BaseMapper<SystemLoginLog> {

    /**
     * 删除指定时间之前、且已结束或失败的登录审计记录。
     * 在线状态由 Sa-Token 当前会话维护，本方法只清理历史审计数据。
     */
    default int deleteExpiredBefore(LocalDateTime cutoffTime, Integer successStatus) {
        return deleteByQuery(QueryWrapper.create().where(
                SYSTEM_LOGIN_LOG.LOGIN_TIME.lt(cutoffTime)
                        .and(SYSTEM_LOGIN_LOG.LOGOUT_TIME.isNotNull()
                                .or(SYSTEM_LOGIN_LOG.LOGIN_STATUS.ne(successStatus)))));
    }
}
