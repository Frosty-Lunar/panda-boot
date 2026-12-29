package com.panda.file.domain.vo.oss;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - OSS 配置详情 VO")
@Data
@SuperBuilder
@NoArgsConstructor
public class FindSystemOssConfigVO extends QuerySystemOssConfigVO {
    @Serial
    private static final long serialVersionUID = 1L;
}
