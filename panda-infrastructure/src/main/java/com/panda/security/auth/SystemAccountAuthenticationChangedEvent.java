package com.panda.security.auth;

/** 账号版本已在业务事务内推进；资源回收订阅者只能在提交后处理。 */
public record SystemAccountAuthenticationChangedEvent(long userId, long authVersion) {
}
