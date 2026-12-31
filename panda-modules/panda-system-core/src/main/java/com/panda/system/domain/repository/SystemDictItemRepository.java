package com.panda.system.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.dict.QuerySystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;

import java.util.Collection;
import java.util.List;

/**
 * 字典项仓储契约。
 */
public interface SystemDictItemRepository extends Repository<SystemDictItem> {

    long countByTypeIds(Collection<Long> dictTypeIds);

    boolean existsByDictTypeIdAndValue(Long dictTypeId, String value, Long excludeId);

    PageResult<SystemDictItem> page(QuerySystemDictItemDTO query);

    List<DictDataVO> listEnabledByTypeCode(String typeCode);

    List<DictDataVO> listEnabledByTypeId(Long dictTypeId);

    List<QueryAllSystemDictVO> listAllEnabledWithType();

    FindSystemDictItemVO findDetailById(Long id);
}
