package com.panda.system.application.service.auth;

import com.panda.common.constant.CacheConstant;
import com.panda.common.exception.BusinessException;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.system.domain.entity.SystemUserUiPreference;
import com.panda.system.domain.repository.SystemUserUiPreferenceRepository;
import com.panda.system.domain.vo.auth.UiPreferenceDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;

/**
 * 用户界面偏好：存 system_user_ui_preference 专表，读取走二级缓存（Caffeine + Redis）。
 * 云端为唯一权威、无乐观锁——最后一次保存生效；前端本地缓存仅作离线兜底。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UiPreferenceService {
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private final SystemUserUiPreferenceRepository repository;
    private final SystemCacheService systemCacheService;
    private final ObjectMapper objectMapper;
    private final UiPreferencePolicy policy;

    public UiPreferenceDocument get(Long userId) {
        if (userId == null) {
            return UiPreferenceDocument.empty();
        }
        UiPreferenceDocument doc = systemCacheService.getOrLoad(
                SystemBusinessCacheTypes.UI_PREFERENCE_DOCUMENT,
                String.valueOf(userId),
                () -> loadFromDb(userId),
                CacheConstant.CACHE_TTL_MEDIUM);
        return doc == null ? UiPreferenceDocument.empty() : doc;
    }

    public UiPreferenceDocument save(Long userId, UiPreferenceDocument input) {
        UiPreferenceDocument checked = policy.validate(input);
        SystemUserUiPreference values = new SystemUserUiPreference()
                .setUserId(userId)
                .setSkinId(checked.skinId())
                .setLayoutConfig(objectMapper.writeValueAsString(checked.layout()))
                .setGeneralConfig(objectMapper.writeValueAsString(checked.general()))
                .setSchemaVersion(1);
        SystemUserUiPreference existing = repository.findByUserId(userId);
        if (existing == null) {
            try {
                repository.save(values);
            } catch (DuplicateKeyException exception) {
                existing = repository.findByUserId(userId);
                if (existing == null) {
                    throw exception;
                }
                updateExisting(existing, values);
            }
        } else {
            updateExisting(existing, values);
        }
        evictQuietly(userId);
        return checked;
    }

    public UiPreferenceDocument reset(Long userId, String scope) {
        if (!Set.of("skin", "layout", "general", "all").contains(scope)) {
            throw new BusinessException(400, "未知的偏好重置范围");
        }
        UiPreferenceDocument current = get(userId);
        boolean all = "all".equals(scope);
        return save(userId, new UiPreferenceDocument(1,
                all || "skin".equals(scope) ? null : current.skinId(),
                all || "layout".equals(scope) ? Map.of() : current.layout(),
                all || "general".equals(scope) ? Map.of() : current.general()));
    }

    private UiPreferenceDocument loadFromDb(Long userId) {
        SystemUserUiPreference row = repository.findByUserId(userId);
        if (row == null) {
            return null;
        }
        return new UiPreferenceDocument(
                row.getSchemaVersion() == null ? 1 : row.getSchemaVersion(),
                row.getSkinId(),
                readMap(row.getLayoutConfig()),
                readMap(row.getGeneralConfig()));
    }

    private void updateExisting(SystemUserUiPreference existing, SystemUserUiPreference values) {
        existing.setSkinId(values.getSkinId());
        existing.setLayoutConfig(values.getLayoutConfig());
        existing.setGeneralConfig(values.getGeneralConfig());
        existing.setSchemaVersion(values.getSchemaVersion());
        repository.update(existing);
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (RuntimeException e) {
            log.warn("界面偏好 JSON 损坏，按空映射处理");
            return Map.of();
        }
    }

    private void evictQuietly(Long userId) {
        try {
            systemCacheService.evict(SystemBusinessCacheTypes.UI_PREFERENCE_DOCUMENT, String.valueOf(userId));
        } catch (RuntimeException e) {
            log.warn("清除用户界面偏好缓存失败: userId={}", userId, e);
        }
    }
}
