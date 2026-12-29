package com.panda.system.application.service.monitor.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.panda.api.log.LoginLogEnrichment;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.TokenFingerprint;
import com.panda.system.application.service.DictLookupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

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
            List<String> tokens = StpSystem.getStpLogic().getTokenValueListByLoginId(userId);
            return tokens != null && tokens.stream().filter(CharSequenceUtil::isNotBlank)
                    .filter(token -> fingerprint.equals(TokenFingerprint.sha256(token)))
                    .anyMatch(token -> isActiveForUser(token, userId));
        } catch (Exception exception) {
            return false;
        }
    }

    private boolean isActiveForUser(String token, Long userId) {
        try {
            return Objects.equals(userId, sessionManager.requireActive(token).userId());
        } catch (RuntimeException exception) {
            return false;
        }
    }
}
