package com.panda.system.application.service;

import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.QuerySystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;

import java.util.List;

public interface SystemMenuService {
    List<GetSystemMenuTreeVO> getSystemMenuTree();

    List<QuerySystemMenuVO> querySystemMenu(QuerySystemMenuDTO querySystemMenuDTO);

    Boolean addSystemMenu(AddSystemMenuDTO addSystemMenuDTO);

    Boolean updateSystemMenu(UpdateSystemMenuDTO updateSystemMenuDTO);

    Boolean deleteSystemMenu(Long id);

    FindSystemMenuVO findSystemMenu(Long id);
}
