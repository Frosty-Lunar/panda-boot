package com.panda.log.store.mysql.dataobject;

import com.mybatisflex.annotation.Table;
import com.panda.framework.entity.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 系统登录日志数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_login_log")
public class SystemLoginLogDO extends BaseDO {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名
     */
    private String username;

    /**
     * 真实姓名
     */
    private String realName;

    /**
     * 登录IP地址
     */
    private String loginIp;

    /**
     * 登录地点
     */
    private String loginLocation;

    /**
     * 浏览器类型
     */
    private String browser;

    /**
     * 操作系统
     */
    private String os;

    /**
     * 用户代理字符串
     */
    private String userAgent;

    /**
     * 登录类型：1-用户名密码登录，2-手机号登录，3-邮箱登录，4-第三方登录
     */
    private Integer loginType;

    /**
     * 登录状态：1-成功，0-失败
     */
    private Integer loginStatus;

    /**
     * 登录消息
     */
    private String loginMessage;

    /**
     * 退出消息
     */
    private String logoutMessage;

    /**
     * 访问令牌的 SHA-256 不可逆指纹，用于登录审计关联，绝不保存原始令牌。
     */
    private String tokenFingerprint;

    /**
     * 登录时间
     */
    private LocalDateTime loginTime;

    /**
     * 退出时间
     */
    private LocalDateTime logoutTime;

    /**
     * 在线时长（秒）
     */
    private Long duration;
}
