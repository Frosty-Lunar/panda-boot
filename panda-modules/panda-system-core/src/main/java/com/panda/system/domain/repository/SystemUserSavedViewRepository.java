package com.panda.system.domain.repository;

import java.util.List;

/**
 * 用户筛选视图仓储契约。底层为独立 JSON 快照表，无对应领域实体。
 */
public interface SystemUserSavedViewRepository {

    record Row(String id, String name, boolean isDefault, int version, String snapshot) {}

    List<Row> list(long userId, String pageKey);

    Long lockOwner(long userId);

    Integer findVersion(long userId, String pageKey, String id);

    void clearOtherDefault(long userId, String pageKey, String id);

    void insert(long userId, String pageKey, Row row);

    int update(long userId, String pageKey, Row row, int expectedVersion);

    int delete(long userId, String pageKey, String id, int version);
}
