package com.panda.job.framework;

import cn.hutool.cron.pattern.CronPattern;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Optional;

/**
 * 基于 Hutool {@link CronPattern} 的 cron 表达式工具。
 *
 * <p>兼容 Quartz 风格的 6/7 段表达式（支持日/周字段的 {@code ?} 占位符与 {@code 0/5} 步进等），
 * 与本系统历史存储的 cron 表达式保持一致。统一以系统默认时区计算。
 */
public final class CronSupport {

    /** cron 表达式最大长度，超过视为非法，避免异常输入。 */
    private static final int MAX_EXPRESSION_LENGTH = 120;

    private CronSupport() {
    }

    /**
     * 校验 cron 表达式是否合法。
     */
    public static boolean isValid(String cronExpression) {
        return parse(cronExpression) != null;
    }

    /**
     * 计算 {@code after} 之后的第一次触发时间；表达式非法或已无未来触发时间时返回空。
     */
    public static Optional<Instant> nextFireTime(String cronExpression, Instant after) {
        CronPattern pattern = parse(cronExpression);
        if (pattern == null) {
            return Optional.empty();
        }
        try {
            Calendar next = pattern.nextMatchAfter(toCalendar(after));
            return next == null ? Optional.empty() : Optional.of(next.toInstant());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * 预览 {@code after} 之后未来 {@code count} 次触发时间。
     */
    public static List<Instant> preview(String cronExpression, Instant after, int count) {
        CronPattern pattern = parse(cronExpression);
        if (pattern == null || count <= 0) {
            return List.of();
        }
        List<Instant> result = new ArrayList<>(count);
        Calendar cursor = toCalendar(after);
        try {
            for (int i = 0; i < count; i++) {
                Calendar next = pattern.nextMatchAfter(cursor);
                if (next == null) {
                    break;
                }
                result.add(next.toInstant());
                cursor = next;
            }
        } catch (RuntimeException e) {
            // 部分非法/边界表达式在匹配阶段才暴露，此时返回已计算出的部分结果。
        }
        return result;
    }

    private static CronPattern parse(String cronExpression) {
        if (cronExpression == null) {
            return null;
        }
        String trimmed = cronExpression.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_EXPRESSION_LENGTH) {
            return null;
        }
        try {
            return new CronPattern(trimmed);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Calendar toCalendar(Instant instant) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(instant.toEpochMilli());
        return calendar;
    }
}
