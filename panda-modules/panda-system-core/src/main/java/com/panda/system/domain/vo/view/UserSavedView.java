package com.panda.system.domain.vo.view;

import tools.jackson.databind.JsonNode;

import java.util.List;

public record UserSavedView(String id, String name, boolean isDefault, int version, Snapshot snapshot) {
    public record Snapshot(JsonNode filters, JsonNode sort, List<String> fieldOrder) {}
}
