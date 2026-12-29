package com.panda.framework.web;

/**
 * 请求处理失败事件。
 * <p>
 * 通用 Web 基座只负责发布事件，异常审计的具体采集与落库由日志模块监听实现，
 * 基础设施层因此不依赖日志契约或存储插件。
 */
public record RequestExceptionEvent(Throwable failure) {
}
