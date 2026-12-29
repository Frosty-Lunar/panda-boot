package com.panda.log.infrastructure.fallback;

import com.panda.api.log.LogEvent;
import com.panda.log.application.port.LogFallback;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.util.Map;

@Slf4j
@Component
public class JsonLogFallback implements LogFallback {
    private static final Logger FALLBACK = LoggerFactory.getLogger("panda.log.fallback");
    private final ObjectMapper mapper;

    public JsonLogFallback(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void write(LogEvent event, String reason) {
        try {
            FALLBACK.error("{}", mapper.writeValueAsString(Map.of(
                    "type", event.type(), "reason", reason, "event", event)));
        } catch (RuntimeException failure) {
            // Never stringify the original object or exception message: both may contain credentials.
            log.error("Log fallback serialization failed: type={}, cause={}",
                    event.type(), failure.getClass().getSimpleName());
        }
    }
}
