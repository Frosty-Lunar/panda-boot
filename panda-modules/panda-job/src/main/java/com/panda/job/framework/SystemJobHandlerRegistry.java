package com.panda.job.framework;

import com.panda.job.framework.SystemJobHandlerVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 收集容器中所有 {@link SystemJobHandler}，按 {@link SystemJobHandlerDefinition#name()} 建立索引。
 */
@Slf4j
@Component
public class SystemJobHandlerRegistry {

    private final Map<String, SystemJobHandler> handlers;
    private final Map<String, SystemJobHandlerVO> handlerInfos;

    public SystemJobHandlerRegistry(List<SystemJobHandler> handlerList) {
        this.handlerInfos = handlerList.stream()
                .map(this::toHandlerInfo)
                .collect(Collectors.toUnmodifiableMap(SystemJobHandlerVO::getHandlerName, Function.identity()));
        this.handlers = handlerList.stream()
                .filter(handler -> handlerInfos.containsKey(resolveDefinition(handler).name()))
                .collect(Collectors.toUnmodifiableMap(handler -> resolveDefinition(handler).name(), Function.identity()));
        log.info("已注册定时任务处理器：{}", handlers.keySet());
    }

    public SystemJobHandler getRequired(String handlerName) {
        SystemJobHandler handler = handlers.get(handlerName);
        if (handler == null) {
            throw new IllegalArgumentException("任务处理器不存在：" + handlerName);
        }
        return handler;
    }

    public SystemJobHandlerVO getRequiredInfo(String handlerName) {
        SystemJobHandlerVO info = handlerInfos.get(handlerName);
        if (info == null) {
            throw new IllegalArgumentException("任务处理器不存在：" + handlerName);
        }
        return info;
    }

    public boolean contains(String handlerName) {
        return handlers.containsKey(handlerName);
    }

    public List<SystemJobHandlerVO> listHandlers() {
        return handlerInfos.values().stream()
                .sorted(Comparator.comparing(SystemJobHandlerVO::getHandlerName))
                .toList();
    }

    private SystemJobHandlerVO toHandlerInfo(SystemJobHandler handler) {
        SystemJobHandlerDefinition definition = resolveDefinition(handler);
        Class<?> targetClass = AopUtils.getTargetClass(handler);
        return new SystemJobHandlerVO(
                definition.group(),
                definition.name(),
                targetClass.getSimpleName(),
                definition.description()
        );
    }

    private SystemJobHandlerDefinition resolveDefinition(SystemJobHandler handler) {
        Class<?> targetClass = AopUtils.getTargetClass(handler);
        SystemJobHandlerDefinition definition = AnnotationUtils.findAnnotation(targetClass, SystemJobHandlerDefinition.class);
        if (definition == null) {
            throw new IllegalStateException("定时任务处理器缺少 @SystemJobHandlerDefinition 注解：" + targetClass.getName());
        }
        return definition;
    }
}
