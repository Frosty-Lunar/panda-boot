package com.panda.system.infrastructure.persistence.dataobject;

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
 * 用户表数据对象。
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_users")
public class SystemUsersDO extends BaseDO {

    private String username;

    private String password;

    private String realName;

    private String email;

    private String mobile;

    private Integer sex;

    private String avatar;

    private String contactAddress;

    private String introduction;

    private Integer status;


    private String loginIp;

    private LocalDateTime loginTime;

    private String remark;
}
