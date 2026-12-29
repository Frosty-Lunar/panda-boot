package com.panda.log.query;

import com.panda.common.entity.PageResult;
import com.panda.log.domain.dto.monitor.loginlog.LoginLogExportDTO;
import com.panda.log.domain.dto.monitor.loginlog.LoginLogQueryDTO;
import com.panda.log.domain.vo.monitor.loginlog.LoginLogExportVO;
import com.panda.api.log.LoginLogVO;

import java.util.List;

/** Login log HTTP/application operations; authentication collection uses LoginLogRecorder. */
public interface SystemLoginLogService {
    PageResult<LoginLogVO> pageQuery(LoginLogQueryDTO queryDTO);
    LoginLogVO getLoginLogById(Long id);
    List<LoginLogExportVO> exportLoginLogs(LoginLogExportDTO exportDTO);
    boolean deleteLoginLog(Long id);
    boolean deleteLoginLogs(List<Long> ids);
    int deleteOldLogs(int days);
}
