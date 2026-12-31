package com.panda.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.application.service.auth.UserSavedViewPolicy;
import com.panda.system.application.service.auth.UserSavedViewPolicy.Edit;
import com.panda.system.application.service.auth.UserSavedViewService;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.view.UserSavedView;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "db-scheduler.enabled=false")
class UserSavedViewServiceIntegrationTest {
    private static final String PAGE = "users";
    private static final String OTHER_PAGE = "roles";

    @Autowired private SystemUsersMapper users;
    @Autowired private UserSavedViewService service;
    @Autowired private UserSavedViewPolicy policy;

    private final List<Long> accounts = new ArrayList<>();
    private long owner;
    private long other;

    @BeforeEach
    void createFixtures() {
        owner = createAccount();
        other = createAccount();
    }

    @AfterEach
    void deleteFixtures() {
        accounts.forEach(users::deleteById);
    }

    @Test
    void isolatesReadsAndWritesByOwnerAndPage() {
        var view = service.create(owner, PAGE, edit("Active", true, 0));
        var otherUserView = service.create(other, PAGE, edit("Active", true, 0));
        var otherPageView = service.create(owner, OTHER_PAGE, edit("Active", true, 0));

        assertEquals(List.of(view), service.list(owner, PAGE));
        assertEquals(List.of(otherUserView), service.list(other, PAGE));
        assertEquals(List.of(otherPageView), service.list(owner, OTHER_PAGE));
        assertEquals(404, assertThrows(BusinessException.class,
                () -> service.update(other, PAGE, view.id(), edit("Private", false, view.version()))).getCode());
        assertEquals(404, assertThrows(BusinessException.class,
                () -> service.delete(owner, OTHER_PAGE, view.id(), view.version())).getCode());
        assertEquals(List.of(view), service.list(owner, PAGE));
    }

    @Test
    void switchingDefaultInvalidatesBothOldUpdateAndOldDelete() {
        var first = service.create(owner, PAGE, edit("Active", true, 0));
        var second = service.create(owner, PAGE, edit("Disabled", false, 0));
        assertEquals(409, assertThrows(BusinessException.class,
                () -> service.update(owner, PAGE, second.id(), edit("Active", true, second.version()))).getCode());
        assertEquals(List.of(first, second), service.list(owner, PAGE));

        var current = service.update(owner, PAGE, second.id(), edit(second.name(), true, second.version()));
        List<UserSavedView> views = service.list(owner, PAGE);
        assertEquals(current, views.getFirst());
        assertTrue(current.isDefault());
        var demoted = views.get(1);
        assertEquals(first.id(), demoted.id());
        assertFalse(demoted.isDefault());
        assertEquals(first.version() + 1, demoted.version());

        assertEquals(409, assertThrows(BusinessException.class,
                () -> service.update(owner, PAGE, first.id(), edit("Old", true, first.version()))).getCode());
        assertEquals(409, assertThrows(BusinessException.class,
                () -> service.delete(owner, PAGE, first.id(), first.version())).getCode());
        assertTrue(service.delete(owner, PAGE, current.id(), current.version()));
        assertEquals(List.of(demoted), service.list(owner, PAGE));
    }

    private long createAccount() {
        String unique = UUID.randomUUID().toString().substring(0, 12);
        var user = SystemUsers.builder().username("sv_" + unique)
                .password(UUID.randomUUID().toString()).realName("筛选视图回归测试").status(0).build();
        users.insertSelective(user);
        accounts.add(user.getId());
        return user.getId();
    }

    private Edit edit(String name, boolean isDefault, int version) {
        String body = """
                {"name":"%s","isDefault":%b,"snapshot":{
                    "filters":{"status":[0]},"sort":[{"field":"status","direction":"asc"}],
                    "fieldOrder":["status","username"]}%s}
                """.formatted(name, isDefault, version == 0 ? "" : ",\"version\":" + version);
        return policy.parse(body.getBytes(StandardCharsets.UTF_8), version > 0);
    }
}
