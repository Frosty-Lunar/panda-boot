package com.panda.log.application.monitor.vo.loginlog;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.write.style.ColumnWidth;
import cn.idev.excel.annotation.write.style.ContentStyle;
import cn.idev.excel.annotation.write.style.HeadStyle;
import cn.idev.excel.enums.poi.HorizontalAlignmentEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 登录日志导出VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@HeadStyle(horizontalAlignment = HorizontalAlignmentEnum.CENTER)
@ContentStyle(horizontalAlignment = HorizontalAlignmentEnum.CENTER)
@Schema(description = "登录日志导出对象")
public class LoginLogExportVO {

    /**
     * 序号
     */
    @ExcelProperty(value = "序号")
    @ColumnWidth(8)
    @Schema(description = "序号")
    private Integer index;

    /**
     * 用户名
     */
    @ExcelProperty(value = "用户名")
    @ColumnWidth(15)
    @Schema(description = "用户名")
    private String username;

    /**
     * 真实姓名
     */
    @ExcelProperty(value = "真实姓名")
    @ColumnWidth(15)
    @Schema(description = "真实姓名")
    private String realName;

    /**
     * 登录IP地址
     */
    @ExcelProperty(value = "登录IP")
    @ColumnWidth(18)
    @Schema(description = "登录IP地址")
    private String loginIp;

    /**
     * 登录地点
     */
    @ExcelProperty(value = "登录地点")
    @ColumnWidth(20)
    @Schema(description = "登录地点")
    private String loginLocation;

    /**
     * 浏览器类型
     */
    @ExcelProperty(value = "浏览器")
    @ColumnWidth(20)
    @Schema(description = "浏览器类型")
    private String browser;

    /**
     * 操作系统
     */
    @ExcelProperty(value = "操作系统")
    @ColumnWidth(20)
    @Schema(description = "操作系统")
    private String os;

    /**
     * 登录类型（原始值）
     */
    @ExcelIgnore
    @Schema(description = "登录类型原始值", hidden = true)
    private Integer loginType;

    /**
     * 登录类型
     */
    @ExcelProperty(value = "登录类型")
    @ColumnWidth(15)
    @Schema(description = "登录类型")
    private String loginTypeText;

    /**
     * 登录状态（原始值）
     */
    @ExcelIgnore
    @Schema(description = "登录状态原始值", hidden = true)
    private Integer loginStatus;

    /**
     * 登录状态
     */
    @ExcelProperty(value = "登录状态")
    @ColumnWidth(12)
    @Schema(description = "登录状态")
    private String loginStatusText;

    /**
     * 登录消息
     */
    @ExcelProperty(value = "登录消息")
    @ColumnWidth(30)
    @Schema(description = "登录消息")
    private String loginMessage;

    /**
     * 登录时间
     */
    @ExcelProperty(value = "登录时间")
    @ColumnWidth(20)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "登录时间")
    private LocalDateTime loginTime;

    /**
     * 退出时间
     */
    @ExcelProperty(value = "退出时间")
    @ColumnWidth(20)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "退出时间")
    private LocalDateTime logoutTime;

    /**
     * 在线时长(原始值,秒)
     */
    @ExcelIgnore
    @Schema(description = "在线时长原始值", hidden = true)
    private Long duration;

    /**
     * 在线时长
     */
    @ExcelProperty(value = "在线时长")
    @ColumnWidth(15)
    @Schema(description = "在线时长")
    private String durationFormatted;
}
