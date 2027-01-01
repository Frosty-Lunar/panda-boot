package com.panda.log.store.mysql.mapper;

import com.panda.log.store.mysql.ApiLogStatsRow;
import com.panda.log.store.mysql.dataobject.SystemApiLogDO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

import static com.panda.log.store.mysql.dataobject.table.SystemApiLogDOTableDef.SYSTEM_API_LOG_DO;
import static com.mybatisflex.core.query.QueryMethods.avg;
import static com.mybatisflex.core.query.QueryMethods.case_;
import static com.mybatisflex.core.query.QueryMethods.count;
import static com.mybatisflex.core.query.QueryMethods.round;
import static com.mybatisflex.core.query.QueryMethods.sum;

@Mapper
public interface SystemApiLogMapper extends BaseMapper<SystemApiLogDO> {

    /**
     * 清空接口日志。基础删除直接复用 MyBatis-Flex 的 BaseMapper 能力。
     */
    default int truncateAll() {
        return deleteByQuery(QueryWrapper.create());
    }

    /**
     * 聚合接口日志统计信息。
     * <p>
     * 全局统计不可避免需要扫描历史日志；将全部指标合并为一次聚合，避免同一页面加载时
     * 对历史表重复执行 count、success count 和 avg 查询。
     * <p>
     * 结果列别名必须与 {@link ApiLogStatsRow} 属性一致：MyBatis 未开启驼峰映射，
     * 下划线别名无法映射到 VO 属性，会导致整行映射失败返回 null。
     */
    default ApiLogStatsRow selectStats(LocalDateTime todayStart, LocalDateTime tomorrowStart) {
        QueryCondition createdToday = SYSTEM_API_LOG_DO.CREATE_TIME.ge(todayStart)
                .and(SYSTEM_API_LOG_DO.CREATE_TIME.lt(tomorrowStart));
        QueryColumn successWhen = case_().when(SYSTEM_API_LOG_DO.SUCCESS.eq(1)).then(1).else_(0).end();
        QueryColumn todayWhen = case_().when(createdToday).then(1).else_(0).end();
        QueryColumn todaySuccessWhen = case_().when(createdToday.and(SYSTEM_API_LOG_DO.SUCCESS.eq(1))).then(1).else_(0).end();
        // 除数用 CASE 兜底为 NULL，避免今日无数据时除零（结果经 nvl 归 0）
        QueryColumn safeTodayTotal = case_().when(sum(todayWhen).eq(0)).then(null).else_(sum(todayWhen)).end();

        return selectOneByQueryAs(QueryWrapper.create()
                .select(count().as("totalCount"),
                        nvl(sum(successWhen)).as("successCount"),
                        count().subtract(nvl(sum(successWhen))).as("failCount"),
                        nvl(round(avg(SYSTEM_API_LOG_DO.DURATION))).as("avgDuration"),
                        nvl(sum(todayWhen)).as("todayCount"),
                        nvl(round(sum(todaySuccessWhen).divide(safeTodayTotal), 4)).as("todaySuccessRate"))
                .from(SYSTEM_API_LOG_DO), ApiLogStatsRow.class);
    }

    /**
     * 聚合结果在空表下为 NULL，统一归 0。
     */
    private QueryColumn nvl(QueryColumn column) {
        return case_().when(column.isNull()).then(0).else_(column).end();
    }

    /**
     * 删除指定时间之前的接口日志。
     *
     * @param cutoffTime 保留边界（不含）
     * @return 实际删除行数
     */
    default int deleteExpiredBefore(LocalDateTime cutoffTime) {
        return deleteByQuery(QueryWrapper.create().where(SYSTEM_API_LOG_DO.CREATE_TIME.lt(cutoffTime)));
    }
}
