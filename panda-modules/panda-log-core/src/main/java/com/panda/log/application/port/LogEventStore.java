package com.panda.log.application.port;

import com.panda.api.log.LogEvent;

import java.util.List;

public interface LogEventStore {
    void writeAll(List<LogEvent> events);
}
