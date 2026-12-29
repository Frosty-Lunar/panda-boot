package com.panda.system.application.service.monitor;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserVO;
import com.panda.system.domain.vo.monitor.onlineuser.OnlineUserStatsVO;

/**
 * 在线用户服务接口
 *
 * @author Panda
 */
public interface SystemOnlineUserService {

    /**
     * 分页查询在线用户
     *
     * @param queryDTO 查询参数
     * @return 在线用户分页
     */
    PageResult<OnlineUserVO> pageQuery(OnlineUserQueryDTO queryDTO);

    /**
     * 获取在线用户统计。
     *
     * @return 在线用户统计
     */
    OnlineUserStatsVO getStats();

    /** 按稳定会话编号幂等撤销，不依赖日志插件。 */
    Boolean revokeSession(String sessionId);

    /** 持久化推进账号版本，旧 access、refresh 与在途旧版本签发全部失效。 */
    Boolean revokeAll(Long userId);
}