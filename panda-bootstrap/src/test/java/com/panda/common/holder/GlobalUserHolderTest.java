package com.panda.common.holder;

import com.panda.common.holder.GlobalUserHolder;
import com.panda.security.auth.StpSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mockStatic;

class GlobalUserHolderTest {

    @Test
    void authenticatedRequestsExposeLoginIdAsUserId() {
        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::isLogin).thenReturn(true);
            system.when(StpSystem::getLoginIdAsLong).thenReturn(42L);

            assertEquals(42L, GlobalUserHolder.getLoginId());
            assertEquals(42L, GlobalUserHolder.getUserId());
            assertEquals(42L, GlobalUserHolder.getLoginIdOrDefault(7L));
        }
    }

    @Test
    void unauthenticatedRequestsReturnNoIdentityAndHonorExplicitDefault() {
        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::isLogin).thenReturn(false);

            assertNull(GlobalUserHolder.getLoginId());
            assertNull(GlobalUserHolder.getUserId());
            assertEquals(7L, GlobalUserHolder.getLoginIdOrDefault(7L));
        }
    }

    @Test
    void missingRequestContextDoesNotLeakAnIdentityOrThrow() {
        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::isLogin).thenThrow(new IllegalStateException("No request context"));

            assertNull(GlobalUserHolder.getLoginId());
            assertNull(GlobalUserHolder.getUserId());
            assertEquals(7L, GlobalUserHolder.getLoginIdOrDefault(7L));
        }
    }
}
