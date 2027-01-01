package com.panda.framework.repository;

import com.panda.framework.entity.BaseEntity;

import java.util.Collection;
import java.util.List;

/**
 * 领域仓储契约。领域服务只依赖本接口，具体 SQL 由基础设施层实现。
 *
 * @param <E> 领域实体类型
 */
public interface Repository<E extends BaseEntity> {

    boolean save(E entity);

    boolean update(E entity);

    boolean removeById(Long id);

    boolean removeByIds(Collection<Long> ids);

    boolean saveBatch(Collection<E> entities);

    boolean updateBatch(Collection<E> entities);

    E findById(Long id);

    List<E> findByIds(Collection<Long> ids);
}
