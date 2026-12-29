package com.panda.common.util;

import com.panda.common.util.DateUtils;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class DateUtilsTest {

    @Test
    void ofReturnsNullForNullInputs() {
        assertNull(DateUtils.of((LocalDateTime) null));
        assertNull(DateUtils.of((Date) null));
    }

    @Test
    void ofRoundTripsLocalDateTimeWithoutLosingSecondPrecision() {
        LocalDateTime expected = LocalDateTime.of(2026, 7, 5, 12, 34, 56);

        Date converted = DateUtils.of(expected);

        assertEquals(expected, DateUtils.of(converted));
    }

    @Test
    void buildTimeWithDatePartsCreatesStartOfDay() {
        Date date = DateUtils.buildTime(2026, 7, 5);

        assertEquals(LocalDateTime.of(2026, 7, 5, 0, 0, 0), DateUtils.of(date));
    }

    @Test
    void buildTimeWithTimePartsCreatesRequestedSecond() {
        Date date = DateUtils.buildTime(2026, 7, 5, 23, 59, 58);

        assertEquals(LocalDateTime.of(2026, 7, 5, 23, 59, 58), DateUtils.of(date));
    }

    @Test
    void maxReturnsKnownDateWhenOtherSideIsNull() {
        Date older = DateUtils.buildTime(2026, 7, 4);
        Date newer = DateUtils.buildTime(2026, 7, 5);
        LocalDateTime earlier = LocalDateTime.of(2026, 7, 4, 0, 0);
        LocalDateTime later = LocalDateTime.of(2026, 7, 5, 0, 0);

        assertSame(newer, DateUtils.max(null, newer));
        assertSame(newer, DateUtils.max(newer, null));
        assertSame(newer, DateUtils.max(older, newer));
        assertSame(later, DateUtils.max(null, later));
        assertSame(later, DateUtils.max(later, null));
        assertSame(later, DateUtils.max(earlier, later));
    }

    @Test
    void datePredicatesRejectNullInsteadOfThrowing() {
        assertFalse(DateUtils.isExpired(null));
        assertFalse(DateUtils.isToday(null));
        assertFalse(DateUtils.isYesterday(null));
    }
}
