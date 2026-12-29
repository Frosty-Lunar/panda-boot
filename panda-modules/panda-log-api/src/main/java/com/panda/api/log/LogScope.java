package com.panda.api.log;

import java.util.Objects;

/** Lexically scoped context: no ThreadLocal cleanup or implicit asynchronous inheritance. */
public final class LogScope {
    private static final ScopedValue<LogActor> ACTOR = ScopedValue.newInstance();

    private LogScope() {
    }

    public static LogActor current() {
        return ACTOR.orElse(LogActor.SYSTEM);
    }

    public static void run(LogActor actor, Runnable action) {
        ScopedValue.where(ACTOR, Objects.requireNonNull(actor)).run(action);
    }

    public static <T, X extends Throwable> T call(LogActor actor, ScopedValue.CallableOp<? extends T, X> action) throws X {
        return ScopedValue.where(ACTOR, Objects.requireNonNull(actor)).call(action);
    }
}
