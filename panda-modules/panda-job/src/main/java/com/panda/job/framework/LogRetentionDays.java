package com.panda.job.framework;

import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;

import java.math.BigDecimal;
import java.util.Map;

public final class LogRetentionDays {
    private static final int MIN_RETAIN_DAYS = 1;
    private static final int MAX_RETAIN_DAYS = 3650;

    private LogRetentionDays() {
    }

    public static int resolve(Map<String, Object> params, int defaultValue) {
        Object value = params.get("retainDays");
        if (value == null) {
            return defaultValue;
        }
        try {
            int retainDays = toInt(value);
            if (retainDays < MIN_RETAIN_DAYS || retainDays > MAX_RETAIN_DAYS) {
                throw invalidRetainDays();
            }
            return retainDays;
        } catch (ArithmeticException | NumberFormatException e) {
            throw invalidRetainDays();
        }
    }

    private static int toInt(Object value) {
        if (value instanceof Number number) {
            return new BigDecimal(number.toString()).intValueExact();
        }
        String text = StrUtil.trimToNull(value.toString());
        if (text == null || !text.matches("[1-9]\\d*")) {
            throw invalidRetainDays();
        }
        return Integer.parseInt(text);
    }

    private static BusinessException invalidRetainDays() {
        return new BusinessException("retainDays 必须是1至3650之间的正整数");
    }
}
