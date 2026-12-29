package com.panda.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * 启用 Spring Framework 7 弹性方法支持（@Retryable / @ConcurrencyLimit）。
 */
@Configuration
@EnableResilientMethods
public class ResilienceConfiguration {
}
