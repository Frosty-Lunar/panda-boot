package com.panda.system.application.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.application.service.auth.UserSavedViewPolicy.Edit;
import com.panda.system.domain.repository.SystemUserSavedViewRepository;
import com.panda.system.domain.repository.SystemUserSavedViewRepository.Row;
import com.panda.system.domain.vo.view.UserSavedView;
import com.panda.system.domain.vo.view.UserSavedView.Snapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserSavedViewService {
    private final SystemUserSavedViewRepository repository;
    private final ObjectMapper objectMapper;
    private final UserPageViewTemplatePolicy pageKeyPolicy;
    private final UserSavedViewPolicy policy;

    public List<UserSavedView> list(long userId, String pageKey) {
        pageKeyPolicy.validatePageKey(pageKey);
        return repository.list(userId, pageKey).stream().map(row -> new UserSavedView(
                row.id(), row.name(), row.isDefault(), row.version(),
                objectMapper.readValue(row.snapshot(), Snapshot.class))).toList();
    }

    @Transactional
    public UserSavedView create(long userId, String pageKey, Edit edit) {
        pageKeyPolicy.validatePageKey(pageKey);
        Row row = row(UUID.randomUUID().toString(), edit, 1);
        lockOwner(userId);
        prepareDefault(userId, pageKey, row);
        try {
            repository.insert(userId, pageKey, row);
        } catch (DuplicateKeyException exception) {
            throw duplicateName();
        }
        return response(row, edit.snapshot());
    }

    @Transactional
    public UserSavedView update(long userId, String pageKey, String id, Edit edit) {
        pageKeyPolicy.validatePageKey(pageKey);
        policy.validateIdentity(id, edit.version());
        Row row = row(id, edit, edit.version() + 1);
        lockOwner(userId);
        requireVersion(userId, pageKey, id, edit.version());
        prepareDefault(userId, pageKey, row);
        try {
            if (repository.update(userId, pageKey, row, edit.version()) != 1) {
                throw staleVersion();
            }
        } catch (DuplicateKeyException exception) {
            throw duplicateName();
        }
        return response(row, edit.snapshot());
    }

    @Transactional
    public boolean delete(long userId, String pageKey, String id, int version) {
        pageKeyPolicy.validatePageKey(pageKey);
        policy.validateIdentity(id, version);
        lockOwner(userId);
        requireVersion(userId, pageKey, id, version);
        if (repository.delete(userId, pageKey, id, version) != 1) {
            throw staleVersion();
        }
        return true;
    }

    private Row row(String id, Edit edit, int version) {
        return new Row(id, edit.name(), edit.isDefault(), version, objectMapper.writeValueAsString(edit.snapshot()));
    }

    private static UserSavedView response(Row row, Snapshot snapshot) {
        return new UserSavedView(row.id(), row.name(), row.isDefault(), row.version(), snapshot);
    }

    private void lockOwner(long userId) {
        if (repository.lockOwner(userId) == null) {
            throw new BusinessException(404, "用户不存在");
        }
    }

    private void requireVersion(long userId, String pageKey, String id, int version) {
        Integer stored = repository.findVersion(userId, pageKey, id);
        if (stored == null) {
            throw new BusinessException(404, "筛选视图不存在");
        }
        if (stored != version) {
            throw staleVersion();
        }
    }

    private void prepareDefault(long userId, String pageKey, Row row) {
        if (row.isDefault()) {
            repository.clearOtherDefault(userId, pageKey, row.id());
        }
    }

    private static BusinessException staleVersion() {
        return new BusinessException(409, "筛选视图已更改，请刷新后重试");
    }

    private static BusinessException duplicateName() {
        return new BusinessException(409, "筛选视图名称已存在");
    }
}
