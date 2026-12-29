package com.panda.log.capture;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.util.Objects;

import java.time.Duration;

@ConfigurationProperties("panda.log.buffer")
public record LogBufferProperties(@DefaultValue("10000") int capacity,
                                  @DefaultValue("500") int batchSize,
                                  @DefaultValue("200ms") Duration flushInterval,
                                  @DefaultValue("5s") Duration shutdownTimeout) {
    public LogBufferProperties {
        Objects.requireNonNull(flushInterval, "flushInterval");
        Objects.requireNonNull(shutdownTimeout, "shutdownTimeout");
        if (capacity < 1 || batchSize < 1 || batchSize > capacity
                || flushInterval.isNegative() || flushInterval.isZero() || flushInterval.toMillis() < 1
                || shutdownTimeout.isNegative() || shutdownTimeout.isZero() || shutdownTimeout.toMillis() < 1) {
            throw new IllegalArgumentException("Invalid panda.log.buffer configuration");
        }
    }
}
