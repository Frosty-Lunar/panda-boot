package com.panda.system.domain.dto.monitor.onlineuser;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 在线用户查询参数
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "在线用户查询参数")
public class OnlineUserQueryDTO extends PageParam {

    @Schema(description = "用户名")
    @Size(max = 30, message = "用户名长度不能超过30个字符")
    private String username;

    @Schema(description = "真实姓名")
    @Size(max = 30, message = "真实姓名长度不能超过30个字符")
    private String realName;

    @Schema(description = "登录 IP，精确匹配")
    @Size(max = 50, message = "登录IP长度不能超过50个字符")
    private String loginIp;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;

}