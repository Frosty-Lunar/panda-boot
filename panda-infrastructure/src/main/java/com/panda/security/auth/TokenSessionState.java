package com.panda.security.auth;

import cn.dev33.satoken.stp.StpLogic;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Objects;

/**
 * Sa-Token 状态化会话有效性判断。
 *
 * <p>账号会话中的终端列表仅用于枚举候选 Token；最终有效性必须由当前 Token 到登录 ID 的映射确认。</p>
 */
@Slf4j
public final class TokenSessionState {

    private TokenSessionState() {
    }

    public static List<String> listActiveTokens(StpLogic stpLogic, Object expectedLoginId) {
        if (stpLogic == null || expectedLoginId == null) {
            return List.of();
        }
        try {
            return listActiveTokens(stpLogic, expectedLoginId, stpLogic.getTokenValueListByLoginId(expectedLoginId));
        } catch (Exception exception) {
            // 枚举失败会让该用户从在线列表消失,必须告警以区分"不在线"与"查询失败"
            log.warn("枚举账号活跃 Token 失败 loginId={}", expectedLoginId, exception);
            return List.of();
        }
    }

    public static List<String> listActiveTokens(StpLogic stpLogic, Object expectedLoginId, List<String> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            return List.of();
        }
        return tokens.stream()
                .filter(token -> isActiveForLoginId(stpLogic, expectedLoginId, token))
                .distinct()
                .toList();
    }

    public static boolean isActiveForLoginId(StpLogic stpLogic, Object expectedLoginId, String tokenValue) {
        if (stpLogic == null || expectedLoginId == null || tokenValue == null || tokenValue.isBlank()) {
            return false;
        }
        try {
            Object actualLoginId = stpLogic.getLoginIdByToken(tokenValue);
            return actualLoginId != null
                    && Objects.equals(String.valueOf(expectedLoginId), String.valueOf(actualLoginId));
        } catch (Exception ignored) {
            return false;
        }
    }
}