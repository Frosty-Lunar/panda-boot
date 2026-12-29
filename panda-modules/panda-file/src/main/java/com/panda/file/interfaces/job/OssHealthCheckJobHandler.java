package com.panda.file.interfaces.job;

import com.panda.job.framework.SystemJobHandler;
import com.panda.job.framework.SystemJobHandlerDefinition;
import com.panda.file.domain.vo.oss.OssHealthCheckVO;
import com.panda.file.application.service.ObjectStorageHealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * OSS 健康检测定时任务处理器。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@SystemJobHandlerDefinition(
        group = "对象存储",
        name = "ossHealthCheckHandler",
        description = "检测所有启用 OSS 配置的可用性"
)
public class OssHealthCheckJobHandler implements SystemJobHandler {

    private final ObjectStorageHealthService objectStorageHealthService;

    @Override
    public void execute(long jobId, Map<String, Object> params) {
        List<OssHealthCheckVO> results = objectStorageHealthService.checkAllEnabled();
        long successCount = results.stream().filter(result -> Boolean.TRUE.equals(result.getSuccess())).count();
        log.info("OSS 健康检测任务执行完成，jobId={}, total={}, success={}, failure={}",
                jobId, results.size(), successCount, results.size() - successCount);
    }
}
