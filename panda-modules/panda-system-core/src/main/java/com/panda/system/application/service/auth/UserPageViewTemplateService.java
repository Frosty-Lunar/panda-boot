package com.panda.system.application.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.domain.entity.SystemUserViewTemplate;
import com.panda.system.domain.repository.SystemUserViewTemplateRepository;
import com.panda.system.domain.vo.view.UserPageViewTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 当前账号的页面视图模板服务。模板按 user_id + page_key 隔离。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserPageViewTemplateService {
    private static final TypeReference<UserPageViewTemplate> TEMPLATE_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, Boolean>> QUERY_FIELD_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, com.panda.system.domain.vo.view.UserPageViewColumn>>
            COLUMN_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<String>> ORDER_TYPE = new TypeReference<>() {};

    private final SystemUserViewTemplateRepository repository;
    private final ObjectMapper objectMapper;
    private final UserPageViewTemplatePolicy policy;

    public UserPageViewTemplate get(Long userId, String pageKey) {
        policy.validatePageKey(pageKey);
        SystemUserViewTemplate row = repository.findByUserAndPage(userId, pageKey);
        return row == null ? UserPageViewTemplate.empty() : read(row);
    }

    public UserPageViewTemplate save(Long userId, String pageKey, UserPageViewTemplate input) {
        policy.validatePageKey(pageKey);
        UserPageViewTemplate checked = policy.validate(input);
        persist(userId, pageKey, checked);
        return checked;
    }

    public UserPageViewTemplate reset(Long userId, String pageKey, String scope) {
        policy.validatePageKey(pageKey);
        if (!Set.of("query", "columns", "all").contains(scope)) {
            throw new BusinessException(400, "未知的页面视图重置范围");
        }
        if ("all".equals(scope)) {
            repository.deleteByUserAndPage(userId, pageKey);
            return UserPageViewTemplate.empty();
        }

        UserPageViewTemplate current = get(userId, pageKey);
        UserPageViewTemplate reset = "query".equals(scope)
                ? new UserPageViewTemplate(
                        current.schemaVersion(), current.queryMode(), Map.of(),
                        current.columns(), current.order())
                : new UserPageViewTemplate(
                        current.schemaVersion(), current.queryMode(), current.queryFields(),
                        Map.of(), List.of());
        UserPageViewTemplate checked = policy.validate(reset);
        if (checked.queryFields().isEmpty() && checked.columns().isEmpty()) {
            repository.deleteByUserAndPage(userId, pageKey);
        } else {
            persist(userId, pageKey, checked);
        }
        return checked;
    }

    private void persist(Long userId, String pageKey, UserPageViewTemplate template) {
        SystemUserViewTemplate existing = repository.findByUserAndPage(userId, pageKey);
        SystemUserViewTemplate values = new SystemUserViewTemplate()
                .setUserId(userId)
                .setPageKey(pageKey)
                .setViewConfig(write(template))
                .setSchemaVersion(1);
        if (existing == null) {
            try {
                repository.save(values);
            } catch (DuplicateKeyException exception) {
                existing = repository.findByUserAndPage(userId, pageKey);
                if (existing == null) {
                    throw exception;
                }
                updateExisting(existing, values);
            }
        } else {
            updateExisting(existing, values);
        }
    }

    private void updateExisting(SystemUserViewTemplate existing, SystemUserViewTemplate values) {
        existing.setViewConfig(values.getViewConfig());
        existing.setSchemaVersion(values.getSchemaVersion());
        repository.update(existing);
    }

    private UserPageViewTemplate read(SystemUserViewTemplate row) {
        try {
            return policy.read(row.getViewConfig());
        } catch (RuntimeException exception) {
            log.warn("页面视图模板 JSON 损坏，按空模板处理: userId={}, pageKey={}",
                    row.getUserId(), row.getPageKey());
            return UserPageViewTemplate.empty();
        }
    }

    private String write(UserPageViewTemplate template) {
        try {
            Map<String, Object> value = Map.of(
                    "schemaVersion", template.schemaVersion(),
                    "queryMode", template.queryMode(),
                    "queryFields", template.queryFields(),
                    "columns", template.columns(),
                    "order", template.order());
            return objectMapper.writeValueAsString(value);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Cannot serialize page view template", exception);
        }
    }
}
