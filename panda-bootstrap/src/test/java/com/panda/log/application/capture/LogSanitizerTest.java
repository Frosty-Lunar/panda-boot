package com.panda.log.application.capture;

import com.panda.log.application.capture.LogSanitizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LogSanitizerTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final LogSanitizer sanitizer = new LogSanitizer(mapper);

    @ParameterizedTest(name = "redacts {0}")
    @ValueSource(strings = {"password", "Pass-WORD", "pwd", "refresh_token", "Authorization", "Set-Cookie",
            "credential", "session_id", "private-key", "accessKeyId", "X-API_KEY", "key", "clientSecret"})
    void sensitiveFieldNamesAreNormalizedAndRedactedRecursively(String field) {
        String secret = "must-not-survive-capture";
        Map<String, ?> input = Map.of(
                field, secret,
                "nested", Map.of(field, secret, "label", "visible"),
                "list", List.of(Map.of(field, secret)),
                "array", new Object[]{Map.of(field, secret)});

        String json = sanitizer.snapshot(input);
        JsonNode root = boundedJson(json);

        assertEquals("***", root.get(field).asString());
        assertEquals("***", root.get("nested").get(field).asString());
        assertEquals("visible", root.get("nested").get("label").asString());
        assertEquals("***", root.get("list").get(0).get(field).asString());
        assertEquals("***", root.get("array").get(0).get(field).asString());
        assertFalse(json.contains(secret));
    }

    @Test
    void sharedCaptureBudgetBoundsWideTreesBeforeSerialization() {
        var visits = new java.util.concurrent.atomic.AtomicInteger();
        Map<String, Object> leaf = new java.util.AbstractMap<>() {
            @Override
            public java.util.Set<Entry<String, Object>> entrySet() {
                visits.incrementAndGet();
                return Map.<String, Object>of("label", "visible").entrySet();
            }
        };
        var branch = java.util.Collections.nCopies(100, leaf);
        var wideTree = java.util.Collections.nCopies(100, branch);

        boundedJson(sanitizer.snapshot(Map.of("tree", wideTree)));

        assertTrue(visits.get() > 0);
        assertTrue(visits.get() <= 1_000, "Per-container bounds alone would traverse all 10000 leaves");
    }

    @Test
    void unknownObjectsAndCustomNumbersAreNotIntrospectedOrStringified() {
        Object unknown = new Object() {
            public String getPassword() {
                throw new AssertionError("Unknown getters must not be invoked");
            }

            @Override
            public String toString() {
                throw new AssertionError("Unknown objects must not be stringified");
            }
        };
        Number customNumber = new UntrustedNumber();

        JsonNode root = boundedJson(assertDoesNotThrow(() -> sanitizer.snapshot(Map.of(
                "unknown", unknown, "number", customNumber, "nested", List.of(unknown, customNumber)))));

        assertEquals("<unsupported>", root.get("unknown").asString());
        assertEquals("<unsupported>", root.get("number").asString());
        assertEquals("<unsupported>", root.get("nested").get(0).asString());
        assertEquals("<unsupported>", root.get("nested").get(1).asString());
    }

    @ParameterizedTest(name = "untrusted Big{0} subclass")
    @ValueSource(strings = {"Integer", "Decimal"})
    void arbitraryNumericSubclassesMustNotBeTrustedOrStringified(String kind) {
        // Regression: instanceof BigInteger/BigDecimal also accepts arbitrary application subclasses.
        Number number = kind.equals("Integer") ? new BigInteger("1") {
            @Override
            public String toString() {
                throw new AssertionError("Untrusted BigInteger.toString must not be invoked");
            }
        } : new BigDecimal("1") {
            @Override
            public String toString() {
                throw new AssertionError("Untrusted BigDecimal.toString must not be invoked");
            }
        };

        JsonNode root = boundedJson(assertDoesNotThrow(() -> sanitizer.snapshot(Map.of("number", number))));

        assertEquals("<unsupported>", root.get("number").asString());
    }

    @Test
    void cyclicInputStopsAtDepthLimitAndStillProducesValidJson() {
        Map<String, Object> cycle = new LinkedHashMap<>();
        cycle.put("self", cycle);

        JsonNode cursor = boundedJson(assertDoesNotThrow(() -> sanitizer.snapshot(cycle)));
        for (int depth = 0; depth < 9; depth++) {
            cursor = cursor.get("self");
        }
        assertEquals("<depth-limit>", cursor.asString());
    }

    @Test
    void longStringsAreBoundedWithoutBreakingEscapedJson() {
        String original = "汉\"\n\\".repeat(600);

        JsonNode root = boundedJson(sanitizer.snapshot(Map.of("text", original)));

        assertEquals(original.substring(0, 1_024) + "<truncated>", root.get("text").asString());
    }

    @Test
    void oversizedUtf8SnapshotUsesSmallValidJsonMarkerRatherThanSlicingBytes() {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int index = 0; index < 10; index++) {
            values.put("field" + index, "汉".repeat(1_000));
        }

        JsonNode root = boundedJson(sanitizer.snapshot(values));

        assertEquals(mapper.readTree("{\"truncated\":true}"), root);
    }

    @Test
    void mapsCollectionsAndPrimitiveArraysHaveBoundedElementCounts() {
        Map<String, Object> entries = new LinkedHashMap<>();
        for (int index = 0; index < 150; index++) {
            entries.put("field" + index, index);
        }
        List<Integer> list = IntStream.range(0, 150).boxed().toList();
        int[] array = IntStream.range(0, 150).toArray();

        JsonNode root = boundedJson(sanitizer.snapshot(Map.of("map", entries, "list", list, "array", array)));

        assertEquals(101, root.get("map").size());
        assertEquals(mapper.readTree("true"), root.get("map").get("_truncated"));
        assertFalse(root.get("map").has("field100"));
        assertEquals(100, root.get("list").size());
        assertEquals(100, root.get("array").size());
        assertEquals(99, root.get("array").get(99).asInt());
    }

    @Test
    void nonStringAndOversizedMapKeysAreIgnoredWithoutStringification() {
        Object unknownKey = new Object() {
            @Override
            public String toString() {
                throw new AssertionError("Non-string map keys must not be stringified");
            }
        };
        Map<Object, Object> nested = new LinkedHashMap<>();
        nested.put(unknownKey, "ignored-non-string");
        nested.put("x".repeat(129), "ignored-oversized-key");
        nested.put("label", "visible");

        JsonNode root = boundedJson(assertDoesNotThrow(() -> sanitizer.snapshot(Map.of("nested", nested))));

        assertEquals(mapper.readTree("{\"nested\":{\"label\":\"visible\"}}"), root);
    }

    @Test
    void nonFiniteAndOversizedNumbersRemainValidJson() {
        JsonNode root = boundedJson(sanitizer.snapshot(Map.of(
                "nan", Double.NaN,
                "infinity", Float.POSITIVE_INFINITY,
                "integer", new BigInteger("9".repeat(129)),
                "decimal", new BigDecimal("9".repeat(129)),
                "finite", 42)));

        assertTrue(root.get("nan").isNull());
        assertTrue(root.get("infinity").isNull());
        assertEquals("<number-limit>", root.get("integer").asString());
        assertEquals("<number-limit>", root.get("decimal").asString());
        assertEquals(42, root.get("finite").asInt());
    }

    @Test
    void serializationFailureReturnsValidMarkerWithoutLeakingFailureMessage() {
        ObjectMapper failingMapper = mock(ObjectMapper.class);
        when(failingMapper.writeValueAsString(any()))
                .thenThrow(new IllegalStateException("password=serializer-secret"));

        String json = new LogSanitizer(failingMapper).snapshot(Map.of("label", "safe"));

        assertEquals(mapper.readTree("{\"captureFailed\":true}"), boundedJson(json));
        assertFalse(json.contains("serializer-secret"));
    }

    private JsonNode boundedJson(String json) {
        assertTrue(json.getBytes(StandardCharsets.UTF_8).length <= 8_192, "Snapshot exceeds its UTF-8 byte budget");
        return assertDoesNotThrow(() -> mapper.readTree(json));
    }

    private static final class UntrustedNumber extends Number {
        @Override
        public int intValue() {
            throw new AssertionError("Unknown numeric conversions must not be invoked");
        }

        @Override
        public long longValue() {
            throw new AssertionError("Unknown numeric conversions must not be invoked");
        }

        @Override
        public float floatValue() {
            throw new AssertionError("Unknown numeric conversions must not be invoked");
        }

        @Override
        public double doubleValue() {
            throw new AssertionError("Unknown numeric conversions must not be invoked");
        }

        @Override
        public String toString() {
            throw new AssertionError("Unknown numbers must not be stringified");
        }
    }
}
