package com.panda.common.util;

import cn.hutool.core.util.StrUtil;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * URL security validation helpers.
 */
public final class UrlValidationUtils {

    private UrlValidationUtils() {
    }

    /**
     * Returns whether the value is either an internal absolute route or an HTTP(S) URL.
     * Internal routes must not be protocol-relative or contain backslashes; external URLs
     * must have a host and must not embed user information.
     */
    public static boolean isInternalRouteOrHttpUrl(String value) {
        if (StrUtil.isBlank(value) || containsControlCharacter(value)) {
            return false;
        }
        if (value.startsWith("/")) {
            return !value.startsWith("//") && !value.contains("\\");
        }
        try {
            URI uri = new URI(value);
            return uri.isAbsolute()
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && StrUtil.isNotBlank(uri.getHost())
                    && StrUtil.isBlank(uri.getUserInfo());
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /**
     * Returns whether the value is a valid internal route path at the specified menu level.
     * External targets belong in link or iframeSrc, never in a Vue Router path.
     */
    public static boolean isInternalRoutePath(String value, boolean rootRoute) {
        if (StrUtil.isBlank(value) || containsControlCharacter(value) || value.contains("\\")) {
            return false;
        }
        if (rootRoute) {
            return value.startsWith("/") && !value.startsWith("//");
        }
        if (value.startsWith("/") || value.startsWith("//")) {
            return false;
        }
        return !value.matches("(?i)[a-z][a-z0-9+.-]*:.*");
    }

    private static boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(character -> character <= 0x1F || character == 0x7F);
    }
}
