package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.QuerySystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.vo.dict.FindSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.system.domain.vo.dict.QuerySystemDictTypeVO;
import com.mybatisflex.core.service.IService;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

public interface SystemDictTypeService extends IService<SystemDictType> {

    Boolean createDictType(AddSystemDictTypeDTO addSystemDictTypeDTO);

    Boolean updateDictType(Long id, UpdateSystemDictTypeDTO updateSystemDictTypeDTO);

    Boolean deleteDictType(Long id);

    Boolean deleteDictTypes(List<Long> ids);

    PageResult<QuerySystemDictTypeVO> pageDictTypes(QuerySystemDictTypeDTO querySystemDictTypeDTO);

    FindSystemDictTypeVO getDictType(Long id);

    List<GetAllSystemDictTypeVO> listDictTypes();

    void exportExcel(HttpServletResponse response, QuerySystemDictTypeDTO querySystemDictTypeDTO);
}
