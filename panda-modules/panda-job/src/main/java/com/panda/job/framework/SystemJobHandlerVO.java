package com.panda.job.framework;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Schema(description = "管理后台 - 定时任务处理器 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SystemJobHandlerVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String handlerGroup;
    private String handlerName;
    private String handlerClassName;
    private String handlerDescription;
}