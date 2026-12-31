package com.panda.system.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;

import java.util.List;

/**
 * 字典类型仓储契约。
 */
public interface SystemDictTypeRepository extends Repository<SystemDictType> {

    boolean existsByNameZhCn(String nameZhCn, Long excludeId);

    boolean existsByNameEn(String nameEn, Long excludeId);

    boolean existsByTypeCode(String typeCode, Long excludeId);

    List<SystemDictType> listAllOrderedById();

    PageResult<SystemDictType> page(QuerySystemDictTypeDTO query);

    List<SystemDictType> listForExport(QuerySystemDictTypeDTO query);
}
