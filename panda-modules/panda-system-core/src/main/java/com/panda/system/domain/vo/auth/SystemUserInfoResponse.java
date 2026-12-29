package com.panda.system.domain.vo.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;
import java.util.Set;

/**
 * 管理端用户信息响应
 *
 * @author Panda
 */
@Schema(description = "管理端用户信息")
@Data
@AllArgsConstructor
public class SystemUserInfoResponse {

    @Schema(description = "用户ID")
    private Long id;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "真实姓名")
    private String realName;

    @Schema(description = "头像")
    private String avatar;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "手机号")
    private String mobile;

    @Schema(description = "性别")
    private Integer sex;

    @Schema(description = "联系地址")
    private String contactAddress;

    @Schema(description = "个人介绍")
    private String introduction;

    @Schema(description = "角色列表")
    private Set<String> roles;

    @Schema(description = "权限列表")
    private List<String> permissions;

    @Schema(description = "首页路径")
    private String homePath;
}
