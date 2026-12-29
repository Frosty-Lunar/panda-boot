package com.panda.system.application.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.domain.vo.auth.UiPreferenceDocument;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Component
public class UiPreferencePolicy {
    public static final int MAX_BYTES = 16_384;
    private static final Set<String> FIELDS = Set.of("schemaVersion", "skinId", "layout", "general");
    private static final Set<String> WIDGETS = Set.of("globalSearch", "preferences", "themeToggle", "languageToggle",
            "timezone", "fullscreen", "refresh", "notification", "lockScreenBtn", "logoutBtn");
    private final ObjectMapper mapper;
    private final JsonNode schema;

    public UiPreferencePolicy(ObjectMapper mapper) {
        this.mapper = mapper;
        try (var input = getClass().getResourceAsStream("/preferences/ui-preferences-schema.json")) {
            if (input == null) throw new IllegalStateException("Missing UI preference schema");
            this.schema = mapper.readTree(input);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load UI preference schema", e);
        }
    }

    public UiPreferenceDocument parse(byte[] bytes) {
        if (bytes.length > MAX_BYTES) throw new BusinessException(413, "偏好配置不能超过 16KB");
        JsonNode root;
        try {
            root = mapper.readTree(bytes);
        } catch (RuntimeException e) {
            throw invalid("JSON");
        }
        if (root == null || !root.isObject() || !hasExactFields(root)) throw invalid("fields");
        if (!root.path("schemaVersion").isInt() || root.path("schemaVersion").intValue() != 1) {
            throw invalid("schemaVersion");
        }
        JsonNode skin = root.path("skinId");
        if (!skin.isNull() && (!skin.isString() || !contains(schema.path("skinIds"), skin))) throw invalid("skinId");
        validateGroup("layout", root.path("layout"));
        validateGroup("general", root.path("general"));
        return mapper.treeToValue(root, UiPreferenceDocument.class);
    }

    public UiPreferenceDocument validate(UiPreferenceDocument document) {
        return parse(mapper.writeValueAsString(document).getBytes(StandardCharsets.UTF_8));
    }

    private boolean hasExactFields(JsonNode root) {
        Set<String> actual = new HashSet<>();
        for (String name : root.propertyNames()) actual.add(name);
        return actual.equals(FIELDS);
    }

    private void validateGroup(String group, JsonNode values) {
        if (!values.isObject()) throw invalid(group);
        JsonNode rules = schema.path(group);
        for (Map.Entry<String, JsonNode> entry : values.properties()) {
            JsonNode rule = rules.path(entry.getKey());
            if (rule.isMissingNode() || !validValue(rule, entry.getValue())) throw invalid(entry.getKey());
        }
    }

    private boolean validValue(JsonNode rule, JsonNode value) {
        if (rule.isArray()) {
            if (rule.get(0).isNumber()) {
                return value.isNumber() && Double.isFinite(value.doubleValue())
                        && value.doubleValue() == Math.rint(value.doubleValue())
                        && value.doubleValue() >= rule.get(0).doubleValue()
                        && value.doubleValue() <= rule.get(1).doubleValue();
            }
            return value.isString() && contains(rule, value);
        }
        if ("boolean".equals(rule.asString())) return value.isBoolean();
        if ("widget-order".equals(rule.asString())) {
            if (!value.isArray() || value.size() > WIDGETS.size()) return false;
            Set<String> seen = new HashSet<>();
            for (JsonNode item : value) {
                if (!item.isString() || !WIDGETS.contains(item.asString()) || !seen.add(item.asString())) return false;
            }
            return true;
        }
        if (!value.isString() || value.asString().length() > 100) return false;
        String text = value.asString();
        return switch (rule.asString()) {
            case "color" -> text.matches("(?i)#[0-9a-f]{3,8}")
                    || text.matches("(?i)(?:hsl|rgb)a?\\([0-9.,% /+-]+\\)");
            case "radius" -> text.matches("(?:0(?:\\.[0-9]{1,3})?|1(?:\\.0{1,3})?)");
            case "timezone" -> ZoneId.getAvailableZoneIds().contains(text) || "UTC".equals(text);
            case "theme-name" -> text.matches("[a-z][a-z0-9-]{0,39}");
            case "text" -> true;
            default -> false;
        };
    }

    private static boolean contains(JsonNode values, JsonNode value) {
        for (JsonNode candidate : values) if (candidate.equals(value)) return true;
        return false;
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(400, "界面偏好字段或取值无效：" + field);
    }
}
