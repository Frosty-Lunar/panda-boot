package com.panda.framework.web;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Web 边界安全配置。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "panda.web")
public class WebSecurityProperties {

    /**
     * 允许提供转发客户端地址的反向代理 IP 或 CIDR，多个值以逗号分隔。
     * 未配置时永不信任 X-Forwarded-For，避免直连请求伪造客户端 IP。
     */
    private String trustedProxies = "";
}
