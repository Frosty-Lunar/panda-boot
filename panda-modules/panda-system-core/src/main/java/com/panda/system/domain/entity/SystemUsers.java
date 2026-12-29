package com.panda.system.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;


@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Table(value = "system_users")
public class SystemUsers extends BaseEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户账号
     */
    @Schema(title = "用户账号")
    private String username;

    /**
     * 密码
     */
    @Schema(title = "密码")
    private String password;

    /**
     * 用户姓名
     */
    @Schema(title = "用户姓名")
    private String realName;

    /**
     * 用户邮箱
     */
    @Schema(title = "用户邮箱")
    private String email;

    /**
     * 手机号码
     */
    @Schema(title = "手机号码")
    private String mobile;

    /**
     * 用户性别
     */
    @Schema(title = "用户性别")
    private Integer sex;

    /**
     * 头像地址
     */
    @Schema(title = "头像地址")
    private String avatar;

    /**
     * 用户自行维护的联系地址
     */
    @Schema(title = "联系地址")
    private String contactAddress;

    /**
     * 用户自行维护的个人介绍
     */
    @Schema(title = "个人介绍")
    private String introduction;

    /**
     * 帐号状态（0正常 1停用）
     */
    @Schema(title = "帐号状态（0正常 1停用）")
    private Integer status;

    @Schema(hidden = true)
    private Long authVersion;

    /**
     * 最后登录IP
     */
    @Schema(title = "最后登录IP")
    private String loginIp;

    /**
     * 最后登录时间
     */
    @Schema(title = "最后登录时间")
    private LocalDateTime loginTime;

    /**
     * 备注
     */
    @Schema(title = "备注")
    private String remark;
}
