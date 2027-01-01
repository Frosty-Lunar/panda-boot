package com.panda.system.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.vo.user.AdvancedFilterField;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.user.ExportSystemUserVO;

import java.util.Collection;
import java.util.List;

/**
 * 用户仓储契约。
 */
public interface SystemUsersRepository extends Repository<SystemUsers> {

    PageResult<SystemUsers> page(QuerySystemUserDTO query);

    boolean existsByUsername(String username, Long excludeId);

    boolean existsByMobile(String mobile, Long excludeId);

    boolean existsByEmail(String email, Long excludeId);

    List<SystemUsers> listByUsernames(Collection<String> usernames);

    SystemUsers findByUsername(String username);

    List<SystemUsers> listByMobiles(Collection<String> mobiles);

    List<SystemUsers> listByEmails(Collection<String> emails);

    List<SystemUsers> listSimple(String keyword, int limit);

    List<SystemUsers> listIdentities(Collection<Long> ids);

    List<SystemUsers> listIdsByUsernameAndRealName(String username, String realName, int limit);

    List<ExportSystemUserVO> listForExport(QuerySystemUserDTO query);

    /** 用户列表高级查询的字段白名单及其类型，供筛选字段元数据接口使用。 */
    List<AdvancedFilterField> filterFields();

    boolean updateSelfProfile(UpdateSystemUserDTO source, String mobile, String email,
                              String contactAddress, String introduction);
}
