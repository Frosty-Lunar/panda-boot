package com.panda.security.auth;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;

/**
 * 系统后台认证与权限上下文。
 *
 * @author Panda
 */
public final class StpSystem {

    private StpSystem() {
    }

    /**
     * 登录类型标识
     */
    public static final String LOGIN_TYPE = "system";

    /**
     * 获取 StpLogic
     */
    public static StpLogic getStpLogic() {
        return SaManager.getStpLogic(LOGIN_TYPE);
    }

    // ==================== 登录相关 ====================

    /**
     * 管理员登录
     *
     * @param id 管理员ID
     */
    public static void login(Object id) {
        getStpLogic().login(id);
    }

    /**
     * 管理员登录（带登录参数）
     *
     * @param id             管理员ID
     * @param loginParameter 登录参数
     */
    public static void login(Object id, SaLoginParameter loginParameter) {
        getStpLogic().login(id, loginParameter);
    }

    /**
     * 管理员退出
     */
    public static void logout() {
        getStpLogic().logout();
    }

    /**
     * 检查是否已登录
     */
    public static boolean isLogin() {
        return getStpLogic().isLogin();
    }

    /**
     * 检查登录（未登录则抛出异常）
     */
    public static void checkLogin() {
        getStpLogic().checkLogin();
    }

    /**
     * 获取当前登录ID
     */
    public static Object getLoginId() {
        return getStpLogic().getLoginId();
    }

    /**
     * 获取当前登录ID（Long类型）
     */
    public static Long getLoginIdAsLong() {
        return getStpLogic().getLoginIdAsLong();
    }

    /**
     * 获取当前登录ID（String类型）
     */
    public static String getLoginIdAsString() {
        return getStpLogic().getLoginIdAsString();
    }

    // ==================== Token 相关 ====================

    /**
     * 获取当前Token值
     */
    public static String getTokenValue() {
        return getStpLogic().getTokenValue();
    }

    // ==================== Session 相关 ====================

    /**
     * 获取当前会话的Session
     */
    public static SaSession getSession() {
        return getStpLogic().getSession();
    }

    /**
     * 根据登录ID获取Session
     */
    public static SaSession getSessionByLoginId(Object loginId) {
        return getStpLogic().getSessionByLoginId(loginId);
    }

    // ==================== 权限相关 ====================

    /**
     * 检查权限
     */
    public static void checkPermission(String permission) {
        getStpLogic().checkPermission(permission);
    }

    /**
     * 是否拥有指定权限
     */
    public static boolean hasPermission(String permission) {
        return getStpLogic().hasPermission(permission);
    }

    /**
     * 检查角色
     */
    public static void checkRole(String role) {
        getStpLogic().checkRole(role);
    }

    /**
     * 是否拥有指定角色
     */
    public static boolean hasRole(String role) {
        return getStpLogic().hasRole(role);
    }
}
