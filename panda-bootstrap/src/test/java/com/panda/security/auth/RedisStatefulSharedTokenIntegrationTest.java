package com.panda.security.auth;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoForRedisTemplate;
import cn.dev33.satoken.json.SaJsonTemplate;
import cn.dev33.satoken.json.SaJsonTemplateForJackson3;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Requires an isolated Redis instance. Run with
 * {@code -Dpanda.redis.integration.enabled=true -Dpanda.redis.integration.port=<port>}.
 */
@EnabledIfSystemProperty(named = "panda.redis.integration.enabled", matches = "true")
class RedisStatefulSharedTokenIntegrationTest {

    private static final long TOKEN_TIMEOUT_SECONDS = 60L;
    private static final String TOKEN_NAME = "panda-auth-it-" + UUID.randomUUID().toString().replace("-", "");
    private static final String ADMIN_LOGIN_TYPE = "it-admin-" + UUID.randomUUID().toString().replace("-", "");
    private static final String USER_LOGIN_TYPE = "it-user-" + UUID.randomUUID().toString().replace("-", "");
    private static final String DEVICE_TYPE = "web";

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static SaTokenDaoForRedisTemplate primaryDao;
    private static StpLogic adminLogic;
    private static StpLogic userLogic;
    private static SaTokenDao originalDao;
    private static SaTokenConfig originalConfig;
    private static SaJsonTemplate originalJsonTemplate;

    @BeforeAll
    static void configureStatefulRedisAuthentication() {
        int port = Integer.getInteger("panda.redis.integration.port", 6387);
        connectionFactory = new LettuceConnectionFactory("127.0.0.1", port);
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        assertEquals("PONG", connectionFactory.getConnection().ping(), "isolated Redis must be reachable");

        originalDao = SaManager.getSaTokenDao();
        originalConfig = SaManager.getConfig();
        originalJsonTemplate = SaManager.getSaJsonTemplate();

        SaTokenConfig config = new SaTokenConfig()
                .setTokenName(TOKEN_NAME)
                .setTimeout(TOKEN_TIMEOUT_SECONDS)
                .setActiveTimeout(-1)
                .setIsConcurrent(true)
                .setIsShare(true)
                .setIsLog(false)
                .setIsPrint(false);
        SaManager.setConfig(config);
        SaManager.setSaJsonTemplate(new SaJsonTemplateForJackson3());

        primaryDao = new SaTokenDaoForRedisTemplate();
        primaryDao.init(connectionFactory);
        SaManager.setSaTokenDao(primaryDao);
        adminLogic = new StpLogic(ADMIN_LOGIN_TYPE);
        userLogic = new StpLogic(USER_LOGIN_TYPE);
    }

    @AfterEach
    void clearIsolatedAuthenticationKeys() {
        Set<String> keys = redisTemplate.keys(TOKEN_NAME + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @AfterAll
    static void restoreGlobalSaTokenState() {
        if (redisTemplate != null) {
            Set<String> keys = redisTemplate.keys(TOKEN_NAME + ":*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        }
        SaManager.removeStpLogic(ADMIN_LOGIN_TYPE);
        SaManager.removeStpLogic(USER_LOGIN_TYPE);
        if (originalDao != null) {
            SaManager.setSaTokenDao(originalDao);
        }
        if (originalJsonTemplate != null) {
            SaManager.setSaJsonTemplate(originalJsonTemplate);
        }
        if (originalConfig != null) {
            SaManager.setConfig(originalConfig);
        }
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void sameDomainAndDeviceReuseOneRedisTokenWithTtl() {
        String firstToken = createSharedToken(adminLogic, 1001L);
        String secondToken = createSharedToken(adminLogic, 1001L);

        assertEquals(firstToken, secondToken);
        assertEquals("1001", String.valueOf(adminLogic.getLoginIdByToken(firstToken)));
        assertEquals(1, adminLogic.getTokenValueListByLoginId(1001L).size());
        assertTrue(adminLogic.getTokenTimeout(firstToken) > 0);
        assertTrue(adminLogic.getTokenTimeout(firstToken) <= TOKEN_TIMEOUT_SECONDS);
        assertTrue(adminLogic.getSessionByLoginId(1001L, false).timeout() > 0);
    }

    @Test
    void loginDomainsDoNotShareOrAcceptTokens() {
        String adminToken = createSharedToken(adminLogic, 1002L);
        String userToken = createSharedToken(userLogic, 1002L);

        assertNotEquals(adminToken, userToken);
        assertEquals("1002", String.valueOf(adminLogic.getLoginIdByToken(adminToken)));
        assertEquals("1002", String.valueOf(userLogic.getLoginIdByToken(userToken)));
        assertNull(adminLogic.getLoginIdByToken(userToken));
        assertNull(userLogic.getLoginIdByToken(adminToken));
    }

    @Test
    void accountSessionStateSurvivesAnIndependentRedisContext() {
        long loginId = 1003L;
        String token = createSharedToken(adminLogic, loginId);
        adminLogic.getSessionByLoginId(loginId).set("panda:it:marker", "redis-round-trip");

        try (RemoteContext remote = openRemoteAdminContext()) {
            assertEquals(String.valueOf(loginId), String.valueOf(remote.logic().getLoginIdByToken(token)));
            SaSession session = remote.logic().getSessionByLoginId(loginId, false);
            assertNotNull(session);
            assertEquals("redis-round-trip", session.get("panda:it:marker"));
        }
    }

    @Test
    void remoteLogoutKickoutAndReplacementInvalidateSharedTokens() {
        assertInvalidatedAcrossContexts(1004L, StpLogic::logoutByTokenValue);
        assertInvalidatedAcrossContexts(1005L, (logic, token) -> logic.kickout(1005L));
        assertInvalidatedAcrossContexts(1006L, (logic, token) -> logic.replaced(1006L));
    }

    private void assertInvalidatedAcrossContexts(long loginId, TokenRevoker revoker) {
        String token = createSharedToken(adminLogic, loginId);
        assertEquals(token, createSharedToken(adminLogic, loginId));

        try (RemoteContext remote = openRemoteAdminContext()) {
            assertEquals(String.valueOf(loginId), String.valueOf(remote.logic().getLoginIdByToken(token)));
            revoker.revoke(remote.logic(), token);
            assertNull(remote.logic().getLoginIdByToken(token));
            assertNull(adminLogic.getLoginIdByToken(token));
        }
    }

    private static String createSharedToken(StpLogic logic, long loginId) {
        return logic.createLoginSession(loginId, new SaLoginParameter()
                .setDeviceType(DEVICE_TYPE)
                .setTimeout(TOKEN_TIMEOUT_SECONDS)
                .setIsConcurrent(true)
                .setIsShare(true));
    }

    private static RemoteContext openRemoteAdminContext() {
        LettuceConnectionFactory remoteFactory = new LettuceConnectionFactory(
                "127.0.0.1", Integer.getInteger("panda.redis.integration.port", 6387));
        remoteFactory.afterPropertiesSet();
        remoteFactory.start();

        SaTokenDaoForRedisTemplate remoteDao = new SaTokenDaoForRedisTemplate();
        remoteDao.init(remoteFactory);
        SaManager.setSaTokenDao(remoteDao);
        return new RemoteContext(new StpLogic(ADMIN_LOGIN_TYPE), remoteFactory);
    }

    @FunctionalInterface
    private interface TokenRevoker {
        void revoke(StpLogic logic, String token);
    }

    private record RemoteContext(StpLogic logic, LettuceConnectionFactory factory) implements AutoCloseable {

        @Override
        public void close() {
            SaManager.removeStpLogic(ADMIN_LOGIN_TYPE);
            SaManager.putStpLogic(adminLogic);
            SaManager.setSaTokenDao(primaryDao);
            factory.destroy();
        }
    }
}
