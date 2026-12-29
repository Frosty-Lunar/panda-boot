package com.panda.job.framework;

import com.panda.job.framework.CronSupport;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CronSupportTest {

    @Test
    void recognizesQuartzStyleExpressionsWithQuestionMark() {
        assertTrue(CronSupport.isValid("0 0 2 * * ?"));
        assertTrue(CronSupport.isValid("0 0/5 * * * ?"));
        assertTrue(CronSupport.isValid("0 0 3 ? * MON"));
    }

    @Test
    void rejectsInvalidAndBlankExpressions() {
        assertFalse(CronSupport.isValid("not a cron"));
        assertFalse(CronSupport.isValid("   "));
        assertFalse(CronSupport.isValid(null));
        assertFalse(CronSupport.isValid("0 0 2 * * ? " + "x".repeat(200)));
    }

    @Test
    void computesNextFireTimeAtExpectedMoment() {
        Optional<Instant> next = CronSupport.nextFireTime("0 0 2 * * ?", Instant.now());
        assertTrue(next.isPresent());
        LocalDateTime fireTime = LocalDateTime.ofInstant(next.get(), ZoneId.systemDefault());
        assertEquals(2, fireTime.getHour());
        assertEquals(0, fireTime.getMinute());
        assertEquals(0, fireTime.getSecond());
    }

    @Test
    void previewReturnsRequestedNumberOfAscendingFireTimes() {
        List<Instant> times = CronSupport.preview("0 0 2 * * ?", Instant.now(), 5);
        assertEquals(5, times.size());
        assertTrue(times.get(0).isBefore(times.get(1)));
        assertTrue(times.stream().allMatch(time -> LocalDateTime.ofInstant(time, ZoneId.systemDefault()).getHour() == 2));
    }

    @Test
    void previewOfInvalidExpressionIsEmpty() {
        assertTrue(CronSupport.preview("not a cron", Instant.now(), 5).isEmpty());
    }
}
