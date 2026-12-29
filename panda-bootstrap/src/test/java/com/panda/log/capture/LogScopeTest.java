package com.panda.log.capture;

import com.panda.api.log.LogActor;
import com.panda.api.log.LogScope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(20)
class LogScopeTest {
    private static final LogActor OUTER = new LogActor(1L, "outer", null, "trace-outer");
    private static final LogActor INNER = new LogActor(2L, "inner", null, "trace-inner");

    @Test
    void unboundScopeUsesSystemActor() {
        assertSame(LogActor.SYSTEM, LogScope.current());
    }

    @Test
    void nestedRunRestoresOuterActorThenSystemActor() {
        LogScope.run(OUTER, () -> {
            assertSame(OUTER, LogScope.current());
            LogScope.run(INNER, () -> assertSame(INNER, LogScope.current()));
            assertSame(OUTER, LogScope.current());
        });

        assertSame(LogActor.SYSTEM, LogScope.current());
    }

    @Test
    void nestedCallReturnsResultAndRestoresEachBinding() throws Exception {
        String result = LogScope.call(OUTER, () -> {
            assertSame(OUTER, LogScope.current());
            String innerResult = LogScope.call(INNER, () -> {
                assertSame(INNER, LogScope.current());
                return "inner-result";
            });
            assertSame(OUTER, LogScope.current());
            return innerResult;
        });

        assertEquals("inner-result", result);
        assertSame(LogActor.SYSTEM, LogScope.current());
    }

    @Test
    void runtimeExceptionRestoresOuterBindingAndEscapingExceptionDoesNotLeak() {
        IllegalStateException failure = new IllegalStateException("expected run failure");

        assertSame(failure, assertThrows(IllegalStateException.class, () -> LogScope.run(OUTER, () -> {
            assertSame(failure, assertThrows(IllegalStateException.class, () -> LogScope.run(INNER, () -> {
                assertSame(INNER, LogScope.current());
                throw failure;
            })));
            assertSame(OUTER, LogScope.current());
            throw failure;
        })));

        assertSame(LogActor.SYSTEM, LogScope.current());
        LogScope.run(INNER, () -> assertSame(INNER, LogScope.current()));
        assertSame(LogActor.SYSTEM, LogScope.current());
    }

    @Test
    void checkedExceptionRestoresOuterBindingAndEscapingExceptionDoesNotLeak() {
        Exception failure = new Exception("expected call failure");

        assertSame(failure, assertThrows(Exception.class, () -> LogScope.call(OUTER, () -> {
            assertSame(failure, assertThrows(Exception.class, () -> LogScope.call(INNER, () -> {
                assertSame(INNER, LogScope.current());
                throw failure;
            })));
            assertSame(OUTER, LogScope.current());
            throw failure;
        })));

        assertSame(LogActor.SYSTEM, LogScope.current());
        assertSame(INNER, assertDoesNotThrow(() -> LogScope.call(INNER, LogScope::current)));
        assertSame(LogActor.SYSTEM, LogScope.current());
    }

    @Test
    void overlappingVirtualThreadScopesRemainIsolatedAndUnbindAfterReturn() throws Exception {
        CountDownLatch bothBound = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<List<LogActor>> first = executor.submit(() -> observeScope(OUTER, bothBound, release));
            Future<List<LogActor>> second = executor.submit(() -> observeScope(INNER, bothBound, release));
            try {
                assertTrue(bothBound.await(5, TimeUnit.SECONDS), "Both scopes must overlap before release");
                assertSame(LogActor.SYSTEM, LogScope.current());
            } finally {
                release.countDown();
            }

            assertEquals(List.of(LogActor.SYSTEM, OUTER, LogActor.SYSTEM), first.get(5, TimeUnit.SECONDS));
            assertEquals(List.of(LogActor.SYSTEM, INNER, LogActor.SYSTEM), second.get(5, TimeUnit.SECONDS));
        }
        assertSame(LogActor.SYSTEM, LogScope.current());
    }

    @Test
    void ordinaryAsyncTaskDoesNotImplicitlyInheritCallingScope() throws Exception {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<LogActor> asynchronousActor = LogScope.call(OUTER, () -> {
                assertSame(OUTER, LogScope.current());
                return executor.submit(LogScope::current);
            });

            assertSame(LogActor.SYSTEM, asynchronousActor.get(5, TimeUnit.SECONDS));
            assertSame(LogActor.SYSTEM, LogScope.current());
        }
    }

    private static List<LogActor> observeScope(LogActor actor, CountDownLatch bothBound,
                                             CountDownLatch release) throws Exception {
        LogActor before = LogScope.current();
        LogActor inside = LogScope.call(actor, () -> {
            bothBound.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS), "Timed out waiting to observe overlapping scopes");
            return LogScope.current();
        });
        return List.of(before, inside, LogScope.current());
    }
}
