package com.panda.framework.repository;

import com.mybatisflex.core.BaseMapper;
import com.panda.framework.entity.BaseDO;
import com.panda.framework.entity.BaseEntity;

import java.util.Collection;
import java.util.List;

/**
 * 仓储实现基类：屏蔽 MyBatis-Flex {@link BaseMapper}，领域实体与数据对象经 Assembler 互转。
 *
 * @param <E>  领域实体
 * @param <DO> 数据对象
 * @param <M>  数据对象对应 Mapper
 */
public abstract class AbstractRepositoryImpl<E extends BaseEntity, DO extends BaseDO, M extends BaseMapper<DO>>
        implements Repository<E> {

    protected final M mapper;

    protected AbstractRepositoryImpl(M mapper) {
        this.mapper = mapper;
    }

    /** 领域实体 → 数据对象 */
    protected abstract DO toDO(E entity);

    /** 数据对象 → 领域实体 */
    protected abstract E toEntity(DO dataObject);

    @Override
    public boolean save(E entity) {
        DO dataObject = toDO(entity);
        int rows = mapper.insert(dataObject, true);
        if (rows > 0) {
            entity.setId(dataObject.getId());
        }
        return rows > 0;
    }

    @Override
    public boolean update(E entity) {
        return mapper.update(toDO(entity), true) > 0;
    }

    @Override
    public boolean removeById(Long id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public boolean removeByIds(Collection<Long> ids) {
        return mapper.deleteBatchByIds(ids) > 0;
    }

    @Override
    public boolean saveBatch(Collection<E> entities) {
        if (entities == null || entities.isEmpty()) {
            return true;
        }
        List<DO> dataObjects = entities.stream().map(this::toDO).toList();
        return mapper.insertBatchSelective(dataObjects) > 0;
    }

    @Override
    public boolean updateBatch(Collection<E> entities) {
        if (entities == null || entities.isEmpty()) {
            return true;
        }
        boolean allUpdated = true;
        for (E entity : entities) {
            allUpdated &= mapper.update(toDO(entity), true) > 0;
        }
        return allUpdated;
    }

    @Override
    public E findById(Long id) {
        DO dataObject = mapper.selectOneById(id);
        return dataObject == null ? null : toEntity(dataObject);
    }

    @Override
    public List<E> findByIds(Collection<Long> ids) {
        return mapper.selectListByIds(ids).stream().map(this::toEntity).toList();
    }
}
