package com.panda.log.application.monitor.vo.apilog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 接口日志详情 VO
 *
 * @author panda
 */
@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Schema(description = "接口日志详情VO")
public class ApiLogDetailVO extends ApiLogVO {

    /**
     * 请求参数
     */
    @Schema(description = "请求参数")
    private String requestParams;

    /**
     * 请求体
     */
    @Schema(description = "请求体")
    private String requestBody;

    /**
     * 请求头信息
     */
    @Schema(description = "请求头信息")
    private String requestHeaders;

    /**
     * 响应体
     */
    @Schema(description = "响应体")
    private String responseBody;

    /**
     * 响应头信息
     */
    @Schema(description = "响应头信息")
    private String responseHeaders;

    /**
     * 用户代理
     */
    @Schema(description = "用户代理")
    private String userAgent;

}
