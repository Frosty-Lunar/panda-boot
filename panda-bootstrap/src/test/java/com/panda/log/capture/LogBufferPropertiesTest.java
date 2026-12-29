package com.panda.log.capture;

import com.panda.log.capture.LogBufferProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LogBufferPropertiesTest {

    @Test
    void omittedValuesUseBoundedProductionDefaults() {
        LogBufferProperties properties = new org.springframework.boot.context.properties.bind.Binder(
                new org.springframework.boot.context.properties.source.MapConfigurationPropertySource(java.util.Map.of()))
                .bindOrCreate("panda.log.buffer", LogBufferProperties.class);

        assertEquals(10_000, properties.capacity());
        assertEquals(500, properties.batchSize());
        assertEquals(Duration.ofMillis(200), properties.flushInterval());
        assertEquals(Duration.ofSeconds(5), properties.shutdownTimeout());
    }

    @Test
    void explicitValuesIncludingMinimumDurationsArePreserved() {
        LogBufferProperties properties = new LogBufferProperties(1, 1,
                Duration.ofMillis(1), Duration.ofMillis(1));

        assertEquals(1, properties.capacity());
        assertEquals(1, properties.batchSize());
        assertEquals(Duration.ofMillis(1), properties.flushInterval());
        assertEquals(Duration.ofMillis(1), properties.shutdownTimeout());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidConfigurations")
    void rejectsInvalidBoundsAndDurations(String description, int capacity, int batchSize,
                                         Duration flushInterval, Duration shutdownTimeout) {
        assertThrows(IllegalArgumentException.class,
                () -> new LogBufferProperties(capacity, batchSize, flushInterval, shutdownTimeout), description);
    }

    private static Stream<Arguments> invalidConfigurations() {
        Duration valid = Duration.ofMillis(1);
        return Stream.of(
                Arguments.of("zero capacity", 0, 1, valid, valid),
                Arguments.of("zero batch size", 1, 0, valid, valid),
                Arguments.of("negative capacity", -1, 1, valid, valid),
                Arguments.of("negative batch size", 1, -1, valid, valid),
                Arguments.of("batch exceeds capacity", 1, 2, valid, valid),
                Arguments.of("zero flush interval", 1, 1, Duration.ZERO, valid),
                Arguments.of("negative flush interval", 1, 1, Duration.ofMillis(-1), valid),
                Arguments.of("sub-millisecond flush interval", 1, 1, Duration.ofNanos(999_999), valid),
                Arguments.of("zero shutdown timeout", 1, 1, valid, Duration.ZERO),
                Arguments.of("negative shutdown timeout", 1, 1, valid, Duration.ofMillis(-1)),
                Arguments.of("sub-millisecond shutdown timeout", 1, 1, valid, Duration.ofNanos(999_999))
        );
    }
}
