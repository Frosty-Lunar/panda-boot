package com.panda.log.application.monitor.vo.apilog;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.format.DateTimeFormat;
import cn.idev.excel.annotation.write.style.ColumnWidth;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import java.time.LocalDateTime;


/**
 * API接口日志导出 VO - 专门用于Excel导出
 * 
 * @author panda
 * @version 1.0
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "API接口日志导出VO")
public class ApiLogExportVO {

    /**
     * 序号
     */
    @Schema(description = "序号")
    @ExcelProperty(value = "序号", index = 0)
    @ColumnWidth(8)
    private Integer serialNumber;

    /**
     * 链路追踪ID
     */
    @Schema(description = "链路追踪ID")
    @ExcelProperty(value = "链路追踪ID", index = 1)
    @ColumnWidth(20)
    private String traceId;

    /**
     * 用户ID - 使用LongStringConverter避免精度丢失
     */
    @Schema(description = "用户ID")
    @ExcelProperty(value = "用户ID", index = 2)
    @ColumnWidth(20)
    private String userId;

    /**
     * 用户名
     */
    @Schema(description = "用户名")
    @ExcelProperty(value = "用户名", index = 3)
    @ColumnWidth(15)
    private String username;

    /**
     * 真实姓名
     */
    @Schema(description = "真实姓名")
    @ExcelProperty(value = "真实姓名", index = 4)
    @ColumnWidth(15)
    private String realName;

    /**
     * 接口名称
     */
    @Schema(description = "接口名称")
    @ExcelProperty(value = "接口名称", index = 5)
    @ColumnWidth(25)
    private String apiName;

    /**
     * 接口描述
     */
    @Schema(description = "接口描述")
    @ExcelProperty(value = "接口描述", index = 6)
    @ColumnWidth(30)
    private String apiDescription;

    /**
     * 请求方式
     */
    @Schema(description = "请求方式")
    @ExcelProperty(value = "请求方式", index = 7)
    @ColumnWidth(10)
    private String requestMethod;

    /**
     * 请求URL
     */
    @Schema(description = "请求URL")
    @ExcelProperty(value = "请求URL", index = 8)
    @ColumnWidth(40)
    private String requestUrl;

    /**
     * 客户端IP
     */
    @Schema(description = "客户端IP")
    @ExcelProperty(value = "客户端IP", index = 9)
    @ColumnWidth(15)
    private String clientIp;

    /**
     * 浏览器类型
     */
    @Schema(description = "浏览器类型")
    @ExcelProperty(value = "浏览器", index = 10)
    @ColumnWidth(15)
    private String browser;

    /**
     * 操作系统
     */
    @Schema(description = "操作系统")
    @ExcelProperty(value = "操作系统", index = 11)
    @ColumnWidth(15)
    private String os;

    /**
     * 开始时间
     */
    @Schema(description = "开始时间")
    @ExcelProperty(value = "开始时间", index = 12)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    @ColumnWidth(20)
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @Schema(description = "结束时间")
    @ExcelProperty(value = "结束时间", index = 13)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    @ColumnWidth(20)
    private LocalDateTime endTime;

    /**
     * 执行时长(毫秒) - 使用LongStringConverter避免精度丢失
     */
    @Schema(description = "执行时长(毫秒)")
    @ExcelProperty(value = "执行时长(ms)", index = 14)
    @ColumnWidth(15)
    private Long duration;

    /**
     * 是否成功
     */
    @Schema(description = "是否成功")
    @ExcelProperty(value = "是否成功请求", index = 15)
    @ColumnWidth(20)
    private String success;

    /**
     * 错误信息
     */
    @Schema(description = "错误信息")
    @ExcelProperty(value = "错误信息", index = 16)
    @ColumnWidth(30)
    private String errorMessage;

    /**
     * 响应状态码
     */
    @Schema(description = "响应状态码")
    @ExcelProperty(value = "响应状态码", index = 17)
    @ColumnWidth(12)
    private Integer responseStatus;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间")
    @ExcelProperty(value = "创建时间", index = 18)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    @ColumnWidth(20)
    private LocalDateTime createTime;
}
