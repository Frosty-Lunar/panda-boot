package com.panda.service.auth;

import com.panda.system.application.service.auth.UiPreferencePolicy;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.vo.auth.UiPreferenceDocument;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UiPreferencePolicyTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final UiPreferencePolicy policy = new UiPreferencePolicy(mapper);

    @Test
    void acceptsAllowlistedIndependentGroups() {
        var document = policy.parse(mapper.writeValueAsBytes(Map.of(
                "schemaVersion", 1, "skinId", "enterprise",
                "layout", Map.of("app.layout", "sidebar-nav"),
                "general", Map.of("theme.mode", "dark"))));
        assertEquals("enterprise", document.skinId());
        assertEquals("sidebar-nav", document.layout().get("app.layout"));
        assertEquals("dark", document.general().get("theme.mode"));
        assertEquals(document, policy.validate(document));
    }

    @Test
    void acceptsEmptyDocumentWithNullSkin() {
        var document = UiPreferenceDocument.empty();
        assertEquals(document, policy.validate(document));
    }

    @Test
    void rejectsObsoleteVersionField() {
        assertInvalid("fields", Map.of(
                "schemaVersion", 1, "version", 0, "skinId", "enterprise",
                "layout", Map.of(), "general", Map.of()));
    }

    @Test
    void rejectsMissingRequiredField() {
        assertInvalid("fields", Map.of(
                "schemaVersion", 1, "skinId", "enterprise", "layout", Map.of()));
    }

    @Test
    void rejectsUnknownFieldsAndOutOfRangeValues() {
        assertInvalid("unknown", Map.of(
                "schemaVersion", 1, "skinId", "enterprise",
                "layout", Map.of("unknown", true), "general", Map.of()));
        assertInvalid("sidebar.width", Map.of(
                "schemaVersion", 1, "skinId", "enterprise",
                "layout", Map.of("sidebar.width", 9999), "general", Map.of()));
    }

    @Test
    void rejectsMalformedValues() {
        assertInvalid("schemaVersion", Map.of(
                "schemaVersion", "1", "skinId", "enterprise",
                "layout", Map.of(), "general", Map.of()));
        assertInvalid("theme.mode", Map.of(
                "schemaVersion", 1, "skinId", "enterprise",
                "layout", Map.of(), "general", Map.of("theme.mode", true)));
    }

    private void assertInvalid(String field, Map<String, Object> document) {
        var exception = assertThrows(BusinessException.class,
                () -> policy.parse(mapper.writeValueAsBytes(document)));
        assertEquals(400, exception.getCode());
        assertEquals("界面偏好字段或取值无效：" + field, exception.getMessage());
    }
}
