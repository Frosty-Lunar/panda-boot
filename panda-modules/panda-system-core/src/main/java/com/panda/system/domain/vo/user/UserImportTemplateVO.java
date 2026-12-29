package com.panda.system.domain.vo.user;

import cn.idev.excel.annotation.ExcelProperty;
import com.panda.common.annotations.DictFormat;
import com.panda.common.constant.DictTypeConstants;
import com.panda.system.domain.convert.DictConvert;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class UserImportTemplateVO implements Serializable {
    @Serial
    private static final long serialVersionUID = -7460513396381955909L;
    @ExcelProperty("登录名称")
    private String username;

    @ExcelProperty("真实姓名")
    private String realName;

    @ExcelProperty("用户邮箱")
    private String email;

    @ExcelProperty("手机号码")
    private String mobile;

    @ExcelProperty(value = "用户性别", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.USER_SEX)
    private Integer sex;

}
