package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.vo.dict.QuerySystemDictItemVO;
import com.mybatisflex.core.service.IService;

import java.util.List;

public interface SystemDictItemService extends IService<SystemDictItem> {
    List<QueryAllSystemDictVO> listAllEnabledDictItems();

    List<QueryAllSystemDictVO> listDictItemsByTypeCodes(List<String> typeCodes);

    Long getDictDataVersion();

    Boolean createDictItem(AddSystemDictItemDTO addSystemDictItemDTO);

    Boolean updateDictItem(Long id, UpdateSystemDictItemDTO updateSystemDictItemDTO);

    Boolean deleteDictItem(Long id);

    Boolean deleteDictItems(List<Long> ids);

    Boolean refreshDictCache();

    PageResult<QuerySystemDictItemVO> pageDictItems(QuerySystemDictItemDTO querySystemDictItemDTO);

    FindSystemDictItemVO getDictItem(Long id);
}
