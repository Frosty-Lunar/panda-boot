package com.panda.security.auth;

import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionAccountValidator;
import com.panda.security.auth.StpSystem;
import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.user.UpdateUserStatusDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.infrastructure.persistence.mapper.SystemRoleMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUserRoleMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemUsersMapper;
import com.panda.system.application.service.SystemAccountSecurityService;
import com.panda.system.application.service.SystemUsersService;
import com.panda.common.util.PasswordUtils;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "db-scheduler.enabled=false")
class SystemAccountVersionIntegrationTest {
    @Autowired private SystemUsersMapper users;
    @Autowired private SystemRoleMapper roles;
    @Autowired private SystemUserRoleMapper links;
    @Autowired private SystemUsersService userService;
    @Autowired private SystemAccountSecurityService security;
    @Autowired private SystemSessionAccountValidator validator;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private SystemSessionManager sessions;
    @Autowired private ObjectMapper json;
    @Autowired private SaTokenDao contextTokenDao;
    @Autowired private SaTokenConfig contextTokenConfig;
    @Autowired private StpLogic contextSystemLogic;
    @LocalServerPort private int port;
    private SaTokenDao previousTokenDao;
    private SaTokenConfig previousTokenConfig;
    private StpLogic previousSystemLogic;
    private Long userId;
    private Long roleId;
    private String username;
    private String password;

    @BeforeEach
    void createDedicatedCommittedAccount() {
        previousTokenDao = SaManager.getSaTokenDao();
        previousTokenConfig = SaManager.getConfig();
        previousSystemLogic = StpSystem.getStpLogic();
        // Cached Spring test contexts must not inherit a DAO from an already closed context.
        SaManager.setSaTokenDao(contextTokenDao);
        SaManager.setConfig(contextTokenConfig);
        SaManager.putStpLogic(contextSystemLogic);
        transaction().executeWithoutResult(status -> {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            var role = SystemRole.builder().name("session-it-" + suffix).code("SESSION_IT_" + suffix)
                    .type(2).status(0).sort(0).build();
            assertEquals(1, roles.insertSelective(role));
            roleId = role.getId();
            username = "sit_" + suffix;
            password = UUID.randomUUID().toString();
            var user = SystemUsers.builder().username(username)
                    .password(PasswordUtils.encode(password)).realName("会话版本回归测试")
                    .status(0).build();
            assertEquals(1, users.insertSelective(user));
            userId = user.getId();
            assertEquals(1, links.insertSelective(SystemUserRole.builder().userId(userId).roleId(roleId).build()));
        });
        assertDoesNotThrow(() -> validator.validate(userId, 0));
    }

    @AfterEach
    void deleteOnlyDedicatedFixtures() {
        try {
            transaction().executeWithoutResult(status -> {
                if (userId != null) users.deleteById(userId);
                if (roleId != null) roles.deleteById(roleId);
            });
        } finally {
            if (previousTokenDao != null) SaManager.setSaTokenDao(previousTokenDao);
            if (previousTokenConfig != null) SaManager.setConfig(previousTokenConfig);
            if (previousSystemLogic != null) SaManager.putStpLogic(previousSystemLogic);
        }
    }

    @Test
    void validatorSeesCommittedRevocationOutsideAnOldRepeatableReadSnapshot() {
        var outer = transaction();
        outer.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        outer.executeWithoutResult(status -> {
            assertEquals(0L, users.selectOneById(userId).getAuthVersion());
            try (var writer = Executors.newSingleThreadExecutor()) {
                writer.submit(() -> transaction().executeWithoutResult(ignored -> security.advanceVersion(userId)))
                        .get(10, TimeUnit.SECONDS);
            } catch (Exception failure) {
                throw new IllegalStateException("Concurrent security transaction failed", failure);
            }
            // The surrounding transaction still has its old MySQL snapshot; the validator must not share it.
            assertEquals(0L, users.selectOneById(userId).getAuthVersion());
            var failure = assertThrows(BusinessException.class, () -> validator.validate(userId, 0));
            assertEquals(401, failure.getCode());
            assertDoesNotThrow(() -> validator.validate(userId, 1));
        });
    }

    @Test
    void disableThenEnableNeverRestoresTheOldCredentialVersion() {
        assertTrue(userService.updateUserStatus(userId, new UpdateUserStatusDTO(1)));
        assertThrows(BusinessException.class, () -> validator.validate(userId, 0));
        assertThrows(BusinessException.class, () -> validator.validate(userId, 1));
        assertTrue(userService.updateUserStatus(userId, new UpdateUserStatusDTO(0)));
        assertThrows(BusinessException.class, () -> validator.validate(userId, 0));
        assertThrows(BusinessException.class, () -> validator.validate(userId, 1));
        assertDoesNotThrow(() -> validator.validate(userId, 2));
    }

    @Test
    void rolledBackVersionAdvanceDoesNotInvalidateCommittedCredentials() {
        transaction().executeWithoutResult(status -> {
            security.advanceVersion(userId);
            assertEquals(1L, users.selectOneById(userId).getAuthVersion());
            status.setRollbackOnly();
        });
        assertDoesNotThrow(() -> validator.validate(userId, 0));
        assertThrows(BusinessException.class, () -> validator.validate(userId, 1));
    }

    @Test
    void deletedAccountCannotAuthenticateEvenWithItsPreviouslyValidVersion() {
        transaction().executeWithoutResult(status -> assertEquals(1, users.deleteById(userId)));
        assertThrows(BusinessException.class, () -> validator.validate(userId, 0));
    }

    @Test
    void realHttpLoginRefreshSingleAndAccountRevocationShareTheStrictAuthority() throws Exception {
        var browserA = HttpClient.newHttpClient();
        var browserB = HttpClient.newHttpClient();
        var first = login(browserA, "browser-A");
        var second = login(browserB, "browser-B");
        String sidA = sessions.requireActive(first.path("accessToken").asString()).sessionId();
        String sidB = sessions.requireActive(second.path("accessToken").asString()).sessionId();
        assertNotEquals(sidA, sidB);

        var rotatedResponse = post(browserA, "/system/auth/refresh", Map.of(
                "refreshToken", first.path("refreshToken").asString(), "deviceId", "browser-A"));
        assertEquals(200, rotatedResponse.statusCode());
        var rotated = json.readTree(rotatedResponse.body()).path("data");
        String rotatedAccess = rotated.path("accessToken").asString();
        assertEquals(sidA, sessions.requireActive(rotatedAccess).sessionId());
        assertEquals(200, info(browserA, first.path("accessToken").asString()));

        assertTrue(sessions.revokeSession(sidA));
        assertEquals(401, info(browserA, rotatedAccess));
        assertEquals(401, post(browserA, "/system/auth/refresh", Map.of(
                "refreshToken", rotated.path("refreshToken").asString(), "deviceId", "browser-A")).statusCode());
        assertEquals(200, info(browserB, second.path("accessToken").asString()));

        transaction().executeWithoutResult(status -> security.advanceVersion(userId));
        assertEquals(401, info(browserB, second.path("accessToken").asString()));
        assertEquals(401, post(browserB, "/system/auth/refresh", Map.of(
                "refreshToken", second.path("refreshToken").asString(), "deviceId", "browser-B")).statusCode());
        assertNotEquals(200, post(browserA, "/admin/auth/login", Map.of()).statusCode());
        assertNotEquals(200, post(browserA, "/user/auth/login", Map.of()).statusCode());
    }

    private JsonNode login(HttpClient client, String deviceId) throws Exception {
        var response = post(client, "/system/auth/login", Map.of(
                "username", username, "password", password, "deviceId", deviceId));
        assertEquals(200, response.statusCode());
        var data = json.readTree(response.body()).path("data");
        assertTrue(data.path("accessToken").isString());
        assertTrue(data.path("refreshToken").isString());
        return data;
    }

    private HttpResponse<String> post(HttpClient client, String path, Map<String, String> body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private int info(HttpClient client, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/system/auth/info"))
                .header("Authorization", "Bearer " + token).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private TransactionTemplate transaction() {
        var template = new TransactionTemplate(transactions);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }
}
