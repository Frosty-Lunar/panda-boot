package com.panda.log.store.mysql.mapper;

import com.panda.log.store.mysql.dataobject.SystemLoginLogDO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

import static com.panda.log.store.mysql.dataobject.table.SystemLoginLogDOTableDef.SYSTEM_LOGIN_LOG_DO;

/**
 * 系统登录日志 Mapper 接口。
 */
@Mapper
public interface SystemLoginLogMapper extends BaseMapper<SystemLoginLogDO> {

    /**
     * 删除指定时间之前、且已结束或失败的登录审计记录。
     * 在线状态由 Sa-Token 当前会话维护，本方法只清理历史审计数据。
     */
    default int deleteExpiredBefore(LocalDateTime cutoffTime, Integer successStatus) {
        return deleteByQuery(QueryWrapper.create().where(
                SYSTEM_LOGIN_LOG_DO.LOGIN_TIME.lt(cutoffTime)
                        .and(SYSTEM_LOGIN_LOG_DO.LOGOUT_TIME.isNotNull()
                                .or(SYSTEM_LOGIN_LOG_DO.LOGIN_STATUS.ne(successStatus)))));
    }
}
