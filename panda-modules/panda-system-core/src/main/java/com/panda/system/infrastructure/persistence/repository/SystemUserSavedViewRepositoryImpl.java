package com.panda.system.infrastructure.persistence.repository;

import com.panda.system.domain.repository.SystemUserSavedViewRepository;
import com.panda.system.infrastructure.persistence.mapper.SystemUserSavedViewMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户筛选视图仓储实现：直接委托底层 JSON 快照表的 Mapper。
 */
@Repository
public class SystemUserSavedViewRepositoryImpl implements SystemUserSavedViewRepository {

    private final SystemUserSavedViewMapper mapper;

    public SystemUserSavedViewRepositoryImpl(SystemUserSavedViewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Row> list(long userId, String pageKey) {
        return mapper.list(userId, pageKey);
    }

    @Override
    public Long lockOwner(long userId) {
        return mapper.lockOwner(userId);
    }

    @Override
    public Integer findVersion(long userId, String pageKey, String id) {
        return mapper.findVersion(userId, pageKey, id);
    }

    @Override
    public void clearOtherDefault(long userId, String pageKey, String id) {
        mapper.clearOtherDefault(userId, pageKey, id);
    }

    @Override
    public void insert(long userId, String pageKey, Row row) {
        mapper.insert(userId, pageKey, row);
    }

    @Override
    public int update(long userId, String pageKey, Row row, int expectedVersion) {
        return mapper.update(userId, pageKey, row, expectedVersion);
    }

    @Override
    public int delete(long userId, String pageKey, String id, int version) {
        return mapper.delete(userId, pageKey, id, version);
    }
}
