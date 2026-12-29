package com.panda.security.auth;

/** 本节点已认证长连接；只传播稳定 SID 或账号版本，不传播访问令牌。 */
public interface AuthenticatedConnectionRegistry {

    void closeBySessionId(String sessionId);

    /** 账号版本推进后，只关闭绑定旧版本的连接。 */
    void closeByAccountVersion(long userId, long authVersion);
}
