package com.panda.job.framework;


import java.util.Map;

/**
 * 定时任务处理器 SPI：一个处理器对应一种可被调度的业务动作。
 *
 * <p>实现类需标注 {@link SystemJobHandlerDefinition} 并注册为 Spring Bean，
 * 由 {@link SystemJobHandlerRegistry} 统一收集。
 */
public interface SystemJobHandler {

    /**
     * 执行任务。
     *
     * @param jobId  任务 ID
     * @param params 已解析的任务参数
     */
    void execute(long jobId, Map<String, Object> params);
}
