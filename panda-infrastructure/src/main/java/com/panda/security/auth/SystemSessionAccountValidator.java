package com.panda.security.auth;

/** Reads authoritative account/role state, never a business cache or an audit log. */
@FunctionalInterface
public interface SystemSessionAccountValidator {
    void validate(long userId, long expectedAuthVersion);
}
