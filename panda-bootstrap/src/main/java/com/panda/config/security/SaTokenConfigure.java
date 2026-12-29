package com.panda.config.security;

import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.fun.strategy.SaCorsHandleFunction;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaHttpMethod;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpLogic;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * [Sa-Token 权限认证] 配置类，统一保护 system 后台接口。
 */
@Configuration
@Slf4j
public class SaTokenConfigure implements WebMvcConfigurer {

    private static final String[] SWAGGER_EXCLUDE_PATTERNS = {
            "/v3/**", "/webjars/**", "/swagger-ui/**", "/swagger-resources/**",
            "/favicon.ico", "/api", "/api-docs", "/api-docs/**",
            "/swagger-ui.html"
    };

    private static final String[] BUSINESS_EXCLUDE_PATTERNS = {
            "/system/auth/login",
            "/system/auth/refresh",
            "/ws/monitor",
            "/ws/notification"
    };

    private static final String CORS_ALLOWED_METHODS = "GET, POST, PUT, DELETE, OPTIONS";
    private static final String CORS_ALLOWED_HEADERS = "Authorization, Content-Type, Accept-Language";

    @Autowired
    private SaTokenConfig saTokenConfig;

    @Autowired
    private SystemSessionManager sessionManager;

    @Value("${panda.cors.allowed-origins:}")
    private String allowedOrigins;

    @Bean
    public SaCorsHandleFunction corsHandle() {
        return (req, res, sto) -> {
            String requestOrigin = req.getHeader("Origin");
            String corsOrigin = resolveCorsOrigin(requestOrigin);
            if (StringUtils.hasText(requestOrigin)) {
                res.setHeader("Vary", "Origin");
            }
            if (StringUtils.hasText(corsOrigin)) {
                res.setHeader("Access-Control-Allow-Origin", corsOrigin)
                        .setHeader("Access-Control-Allow-Credentials", "true")
                        .setHeader("Access-Control-Allow-Methods", CORS_ALLOWED_METHODS)
                        .setHeader("Access-Control-Allow-Headers", CORS_ALLOWED_HEADERS)
                        .setHeader("Access-Control-Max-Age", "3600");
            }

            SaRouter.match(SaHttpMethod.OPTIONS)
                    .free(r -> log.debug("--------OPTIONS预检请求，不做处理--------"))
                    .back();
        };
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(this::checkAuthorizedRequest)).addPathPatterns("/**");
    }

    void checkAuthorizedRequest(Object ignored) {
        SaRouter.match("/system/**")
                .notMatch(SWAGGER_EXCLUDE_PATTERNS)
                .notMatch(BUSINESS_EXCLUDE_PATTERNS)
                .check(this::checkSystemAuthentication);

        SaRouter.match("/**")
                .notMatch(SWAGGER_EXCLUDE_PATTERNS)
                .notMatch(BUSINESS_EXCLUDE_PATTERNS)
                .notMatch("/system/**")
                .check(this::denyUnknownBusinessRequest);
    }

    private void checkSystemAuthentication(Object ignored) {
        StpSystem.checkLogin();
        sessionManager.requireActive(StpSystem.getTokenValue());
    }

    private void denyUnknownBusinessRequest(Object ignored) {
        throw new NotPermissionException("route:access", StpSystem.LOGIN_TYPE);
    }

    @Bean
    @Primary
    public StpLogic stpLogicSystem() {
        log.info("Sa-Token system 状态化配置已加载: tokenName={}, timeout={}",
                saTokenConfig.getTokenName(), saTokenConfig.getTimeout());
        return new StpLogic(StpSystem.LOGIN_TYPE);
    }

    String resolveCorsOrigin(String requestOrigin) {
        String trimmedAllowedOrigins = allowedOrigins == null ? "" : allowedOrigins.trim();
        if ("*".equals(trimmedAllowedOrigins) || !StringUtils.hasText(requestOrigin)) {
            return null;
        }

        Set<String> allowOriginSet = Arrays.stream(trimmedAllowedOrigins.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        return allowOriginSet.contains(requestOrigin) ? requestOrigin : null;
    }
}
