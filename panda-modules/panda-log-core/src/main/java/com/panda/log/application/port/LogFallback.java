package com.panda.log.application.port;

import com.panda.api.log.LogEvent;

@FunctionalInterface
public interface LogFallback {
    void write(LogEvent event, String reason);
}
