package com.panda.system.domain.vo.auth;

import java.util.Map;

/** Flat, allowlisted preference paths, not arbitrary Vben runtime state. */
public record UiPreferenceDocument(int schemaVersion, String skinId,
                                   Map<String, Object> layout, Map<String, Object> general) {
    public static UiPreferenceDocument empty() {
        return new UiPreferenceDocument(1, null, Map.of(), Map.of());
    }
}
