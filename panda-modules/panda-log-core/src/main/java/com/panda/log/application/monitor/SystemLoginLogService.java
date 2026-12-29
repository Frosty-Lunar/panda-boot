package com.panda.log.application.monitor;

import com.panda.api.log.LoginLogVO;
import com.panda.common.entity.PageResult;
import com.panda.log.application.monitor.dto.loginlog.LoginLogExportDTO;
import com.panda.log.application.monitor.dto.loginlog.LoginLogQueryDTO;
import com.panda.log.application.monitor.vo.loginlog.LoginLogExportVO;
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
