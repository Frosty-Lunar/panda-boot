package com.panda.log.application.capture;

import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.lang.reflect.Array;
import java.nio.charset.StandardCharsets;
import java.time.temporal.TemporalAccessor;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Bounded structured capture; never introspects arbitrary entities or calls their toString(). */
@Component
public class LogSanitizer {
    private static final int MAX_BYTES = 8_192;
    private static final List<String> SENSITIVE = List.of(
            "password", "passwd", "pwd", "token", "secret", "authorization", "cookie",
            "credential", "sessionid", "privatekey", "accesskey", "apikey");
    private final ObjectMapper mapper;

    public LogSanitizer(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String snapshot(Map<String, ?> values) {
        try {
            String json = mapper.writeValueAsString(sanitize(values, 0, new int[]{1_000}));
            if (json.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES) {
                return json;
            }
            // Preserve valid JSON and the byte budget even for non-ASCII input or escaped characters.
            return mapper.writeValueAsString(Map.of("truncated", true));
        } catch (RuntimeException failure) {
            return "{\"captureFailed\":true}";
        }
    }

    private Object sanitize(Object value, int depth, int[] remaining) {
        // A shared per-capture budget also bounds wide trees, not just each individual container.
        if (--remaining[0] < 0) {
            return "<value-limit>";
        }
        if (value == null || value instanceof Boolean) {
            return value;
        }
        if (depth > 8) {
            return "<depth-limit>";
        }
        if (value instanceof String text) {
            return text.length() <= 1_024 ? text : text.substring(0, 1_024) + "<truncated>";
        }
        if (value instanceof Number number) {
            // Only immutable JDK numeric values; arbitrary Number subclasses may expose mutable state.
            return switch (number) {
                case Byte n -> n;
                case Short n -> n;
                case Integer n -> n;
                case Long n -> n;
                case Float n -> Float.isFinite(n) ? n : null;
                case Double n -> Double.isFinite(n) ? n : null;
                case java.math.BigDecimal n when n.getClass() == java.math.BigDecimal.class ->
                        n.toString().length() <= 128 ? n : "<number-limit>";
                case java.math.BigInteger n when n.getClass() == java.math.BigInteger.class ->
                        n.toString().length() <= 128 ? n : "<number-limit>";
                default -> "<unsupported>";
            };
        }
        if (value instanceof Enum<?> constant) {
            return constant.name();
        }
        if (value instanceof TemporalAccessor temporal && temporal.getClass().getPackageName().equals("java.time")) {
            return temporal.toString();
        }
        if (value instanceof Map<?, ?> map) {
            var result = new LinkedHashMap<String, Object>();
            int count = 0;
            for (var entry : map.entrySet()) {
                if (++count > 100 || remaining[0] <= 0) {
                    result.put("_truncated", true);
                    break;
                }
                if (!(entry.getKey() instanceof String key) || key.length() > 128) {
                    continue;
                }
                String normalized = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                boolean sensitive = normalized.equals("key") || SENSITIVE.stream().anyMatch(normalized::contains);
                result.put(key, sensitive ? "***" : sanitize(entry.getValue(), depth + 1, remaining));
            }
            return result;
        }
        if (value instanceof Collection<?> values) {
            return values.stream().limit(100).takeWhile(item -> remaining[0] > 0)
                    .map(item -> sanitize(item, depth + 1, remaining)).toList();
        }
        if (value.getClass().isArray()) {
            var result = new java.util.ArrayList<>();
            for (int index = 0; index < Math.min(Array.getLength(value), 100) && remaining[0] > 0; index++) {
                result.add(sanitize(Array.get(value, index), depth + 1, remaining));
            }
            return result;
        }
        return "<unsupported>";
    }
}
