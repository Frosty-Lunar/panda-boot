package com.panda.system.application.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.domain.vo.view.UserSavedView.Snapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserSavedViewPolicy {
    public static final int MAX_BYTES = 32_768;
    private static final int MAX_DEPTH = 16;
    private static final int MAX_FIELD_ORDER = 80;
    private static final Set<String> EDIT_FIELDS = Set.of("name", "isDefault", "snapshot", "version");
    private static final Set<String> SNAPSHOT_FIELDS = Set.of("filters", "sort", "fieldOrder");
    private static final Set<String> UNSAFE_KEYS = Set.of("__proto__", "prototype", "constructor");

    private final ObjectMapper mapper;

    public record Edit(String name, boolean isDefault, Snapshot snapshot, int version) {}

    public Edit parse(byte[] body, boolean update) {
        if (body.length > MAX_BYTES) {
            throw new BusinessException(413, "筛选视图不能超过 32KB");
        }
        JsonNode root;
        try {
            root = mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(body);
        } catch (RuntimeException exception) {
            throw invalid("JSON");
        }
        requireFields(root, EDIT_FIELDS, "body");
        JsonNode nameNode = root.path("name");
        String name = nameNode.isString() ? nameNode.asString().strip() : "";
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 80 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw invalid("name");
        }
        if (!root.path("isDefault").isBoolean()) {
            throw invalid("isDefault");
        }
        int version = 0;
        if (update) {
            JsonNode value = root.path("version");
            if (!value.isInt() || value.intValue() < 1) {
                throw invalid("version");
            }
            version = value.intValue();
        } else if (root.has("version")) {
            throw invalid("version");
        }
        JsonNode snapshot = root.path("snapshot");
        requireFields(snapshot, SNAPSHOT_FIELDS, "snapshot");
        JsonNode filters = readContainer(snapshot.get("filters"), "filters");
        JsonNode sort = readContainer(snapshot.get("sort"), "sort");
        JsonNode order = snapshot.path("fieldOrder");
        if (!order.isArray() || order.size() > MAX_FIELD_ORDER) {
            throw invalid("fieldOrder");
        }
        Set<String> seen = new HashSet<>();
        List<String> fieldOrder = new ArrayList<>(order.size());
        for (JsonNode value : order) {
            String field = value.isString() ? value.asString() : "";
            if (field.isBlank() || field.length() > 128 || UNSAFE_KEYS.contains(field)
                    || field.codePoints().anyMatch(Character::isISOControl) || !seen.add(field)) {
                throw invalid("fieldOrder");
            }
            fieldOrder.add(field);
        }
        return new Edit(name, root.path("isDefault").asBoolean(), new Snapshot(filters, sort, List.copyOf(fieldOrder)), version);
    }

    public void validateIdentity(String id, int version) {
        if (version < 1) {
            throw invalid("version");
        }
        try {
            if (!UUID.fromString(id).toString().equals(id)) {
                throw invalid("id");
            }
        } catch (IllegalArgumentException exception) {
            throw invalid("id");
        }
    }

    private static void requireFields(JsonNode node, Set<String> fields, String name) {
        if (node == null || !node.isObject()) {
            throw invalid(name);
        }
        for (String field : node.propertyNames()) {
            if (!fields.contains(field)) {
                throw invalid(name);
            }
        }
    }

    private static JsonNode readContainer(JsonNode node, String name) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isObject() && !node.isArray()) {
            throw invalid(name);
        }
        validateJson(node, name, 0);
        return node;
    }

    private static void validateJson(JsonNode node, String name, int depth) {
        if (depth > MAX_DEPTH) {
            throw invalid(name);
        }
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                if (UNSAFE_KEYS.contains(field.getKey())) {
                    throw invalid(name);
                }
                validateJson(field.getValue(), name, depth + 1);
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                validateJson(item, name, depth + 1);
            }
        }
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(400, "无效的筛选视图参数：" + field);
    }
}
