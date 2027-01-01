package com.panda.system.application.service.monitor.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.panda.api.log.LoginLogEnrichment;
import com.panda.security.auth.SystemSessionManager;
import com.panda.system.application.service.DictLookupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Keeps dictionary and live session integration in the system domain. */
@Component
@RequiredArgsConstructor
public class LoginLogEnrichmentImpl implements LoginLogEnrichment {
    private final DictLookupService dictLookupService;
    private final SystemSessionManager sessionManager;

    @Override
    public String labelOf(String typeCode, Object value) { return dictLookupService.labelOf(typeCode, value); }

    @Override
    public boolean isTokenOnline(Long userId, String fingerprint) {
        if (userId == null || CharSequenceUtil.isBlank(fingerprint)) { return false; }
        try {
            return sessionManager.isOnline(userId, fingerprint);
        } catch (RuntimeException exception) {
            return false;
        }
    }
}
