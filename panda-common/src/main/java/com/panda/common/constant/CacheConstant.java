package com.panda.common.constant;

import com.panda.common.namespace.ProductNamespace;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 缓存常量定义类
 * <p>用于定义系统中使用的缓存键名常量</p>
 */
public final class CacheConstant {

    private CacheConstant() {
    }

    /**
     * Redis 短生命周期状态键前缀（产品命名空间统一派生）。
     * 状态域只存字符串计数器、索引和集合成员，不存业务对象或认证会话。
     */
    public static String statePrefix() {
        return ProductNamespace.current() + ":STATE";
    }

    private static final Base64.Encoder STATE_SEGMENT_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder STATE_SEGMENT_DECODER = Base64.getUrlDecoder();
    private static final Pattern SHA_256_FINGERPRINT_PATTERN = Pattern.compile("[0-9a-f]{64}");


    /**
     * 全量缓存使用的固定 key 片段。
     */
    public static final String CACHE_KEY_ALL = "all";

    // ==================== 系统配置相关缓存 ====================
    /**
     * 系统配置值缓存（system_config 表读取路径，统一由缓存服务管理）。
     * key: config:value:{configKey}
     */
    public static final String CONFIG_VALUE = "config:value";

    // ==================== 用户相关缓存 ====================
    /**
     * 用户界面偏好缓存（system_user_ui_preference 表读取路径）。
     * key: user:ui-preference:{userId}
     */
    public static final String UI_PREFERENCE = "user:ui-preference";

    /**
     * 用户信息缓存。
     * key: user:info:{userId}
     */
    public static final String USER_INFO = "user:info";

    /**
     * 用户角色 ID 列表缓存。
     * key: user:role:ids:{userId}
     */
    public static final String USER_ROLE_IDS = "user:role:ids";

    /**
     * 用户角色详情缓存。
     * key: user:roles:{userId|loginType:userId|userId_raw}
     */
    public static final String USER_ROLES = "user:roles";

    /**
     * 用户角色关联缓存。
     * key: user:role:relations:{userId}
     */
    public static final String USER_ROLE_RELATIONS = "user:role:relations";

    /**
     * 用户权限编码集合缓存。
     * key: user:permission:codes:{loginType:userId}
     */
    public static final String USER_PERMISSION_CODES = "user:permission:codes";

    /**
     * 用户菜单树缓存。
     * key: user:menu:tree:{loginType:userId}
     */
    public static final String USER_MENU_TREE = "user:menu:tree";

    // ==================== 角色相关缓存 ====================
    /**
     * 角色信息缓存。
     * key: role:info:{roleId}
     */
    public static final String ROLE_INFO = "role:info";

    /**
     * 角色列表缓存。
     * key: role:list:enabled:{all|queryKey}
     */
    public static final String ROLE_LIST_ENABLED = "role:list:enabled";

    /**
     * 角色菜单关联缓存。
     * key: role:menus:{roleId}
     */
    public static final String ROLE_MENUS = "role:menus";

    // ==================== 菜单相关缓存 ====================
    /**
     * 菜单信息缓存。
     * key: menu:info:{menuId}
     */
    public static final String MENU_INFO = "menu:info";

    /**
     * 启用菜单列表缓存。
     * key: menu:list:enabled:{all|queryKey}
     */
    public static final String MENU_LIST_ENABLED = "menu:list:enabled";

    // ==================== 字典相关缓存 ====================
    /**
     * 字典类型信息缓存。
     * key: dict:type:by-id:{id}
     */
    public static final String DICT_TYPE_INFO = "dict:type:by-id";

    /**
     * 所有字典类型列表缓存。
     * key: dict:type:list:{all}
     */
    public static final String DICT_TYPE_LIST_ALL = "dict:type:list";

    /**
     * 字典项列表缓存（按类型 ID）。
     * key: dict:item:list:by-type-id:{dictTypeId}
     */
    public static final String DICT_ITEM_LIST_BY_TYPE_ID = "dict:item:list:by-type-id";

    /**
     * 字典项列表缓存（按类型编码）。
     * key: dict:item:list:by-type-code:{typeCode}
     */
    public static final String DICT_ITEM_LIST_BY_TYPE_CODE = "dict:item:list:by-type-code";

    /**
     * 全量启用字典项缓存。
     * key: dict:item:all-enabled:{all}
     */
    public static final String DICT_ITEM_ALL_ENABLED = "dict:item:all-enabled";

    /**
     * 字典项详情缓存。
     * key: dict:item:info:{id}
     */
    public static final String DICT_ITEM_INFO = "dict:item:info";

    // ==================== 认证相关缓存 ====================
    // ==================== 登录安全相关缓存 ====================
    /**
     * 管理端登录失败计数的登录范围。
     * key: {product.namespace}:STATE:login:fail:{base64url(loginScope)}:{sha256(normalizedLoginIdentifier + clientIp)}
     */
    public static final String SYSTEM_LOGIN_FAIL_COUNT = "system";

    /**
     * 登录失败计数最大次数。
     */
    public static final int LOGIN_FAIL_MAX_COUNT = 5;

    /**
     * 登录失败锁定时间（秒）- 15 分钟。
     */
    public static final long LOGIN_FAIL_LOCK_SECONDS = 15 * 60L;

    // ==================== 缓存过期时间常量（秒） ====================
    /**
     * 短期缓存过期时间 - 5 分钟。
     */
    public static final long CACHE_TTL_SHORT = 5 * 60L;

    /**
     * 中期缓存过期时间 - 30 分钟。
     */
    public static final long CACHE_TTL_MEDIUM = 30 * 60L;

    /**
     * 长期缓存过期时间 - 2 小时。
     */
    public static final long CACHE_TTL_LONG = 2 * 60 * 60L;

    /**
     * 超长期缓存过期时间 - 24 小时。
     */
    public static final long CACHE_TTL_EXTRA_LONG = 24 * 60 * 60L;

    /**
     * 规范化业务缓存键名前缀。
     *
     * @param keyPrefix 原始前缀
     * @return 以冒号结尾的业务缓存键名前缀
     * @throws IllegalArgumentException 当前缀为空时抛出
     */
    public static String normalizeKeyPrefix(String keyPrefix) {
        if (keyPrefix == null || keyPrefix.isBlank()) {
            throw new IllegalArgumentException("业务缓存键名前缀不能为空");
        }
        String normalized = keyPrefix.trim();
        return normalized.endsWith(":") ? normalized : normalized + ":";
    }

    /**
     * 使用指定业务前缀构建完整缓存键名。
     *
     * @param keyPrefix 业务缓存键名前缀
     * @param cacheKey  缓存键名
     * @param params    参数
     * @return 完整的业务缓存键名
     */
    public static String buildKeyWithPrefix(String keyPrefix, String cacheKey, Object... params) {
        String normalizedPrefix = normalizeKeyPrefix(keyPrefix);
        if (params == null || params.length == 0) {
            return normalizedPrefix + cacheKey;
        }
        StringBuilder keyBuilder = new StringBuilder(normalizedPrefix).append(cacheKey);
        for (Object param : params) {
            keyBuilder.append(":").append(param);
        }
        return keyBuilder.toString();
    }

    /**
     * 使用指定业务前缀构建缓存通配模式。
     *
     * @param keyPrefix 业务缓存键名前缀
     * @param cacheName 缓存名称
     * @return 完整的缓存通配模式
     */
    public static String buildPatternWithPrefix(String keyPrefix, String cacheName) {
        return buildKeyWithPrefix(keyPrefix, cacheName) + ":*";
    }

    /**
     * 构建登录失败计数状态键。
     *
     * <p>登录范围使用 URL-safe Base64 编码，避免登录域、未来租户范围或分隔符组合发生碰撞；
     * 指纹由调用方提供的 SHA-256 十六进制值组成，不写入原始登录标识或客户端地址。</p>
     *
     * @param loginScope 登录/租户范围
     * @param fingerprint 已脱敏的登录尝试标识
     * @return Redis 状态键名
     */
    public static String buildLoginFailStateKey(String loginScope, String fingerprint) {
        String normalizedFingerprint = requireStateText(fingerprint, "fingerprint");
        if (!SHA_256_FINGERPRINT_PATTERN.matcher(normalizedFingerprint).matches()) {
            throw new IllegalArgumentException("fingerprint必须是 SHA-256 十六进制摘要");
        }
        return statePrefix() + ":login:fail:" + encodeStateSegment(loginScope) + ":"
                + normalizedFingerprint;
    }


    private static String encodeStateSegment(String value) {
        return STATE_SEGMENT_ENCODER.encodeToString(requireStateText(value, "state segment")
                .getBytes(StandardCharsets.UTF_8));
    }

    private static String decodeStateSegment(String value) {
        return new String(STATE_SEGMENT_DECODER.decode(requireStateText(value, "encoded state segment")),
                StandardCharsets.UTF_8);
    }

    private static String requireStateText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + "不能为空");
        }
        return value;
    }
}
