package com.panda.security.auth;

/** 本节点已认证长连接；只传播稳定 token 或账号 ID，不传播 access 令牌值以外的凭证。 */
public interface AuthenticatedConnectionRegistry {

    void closeBySessionId(String sessionId);

    /** 账号被禁用、删除或角色变更后，关闭该账号的全部连接。 */
    void closeByUserId(long userId);
}
