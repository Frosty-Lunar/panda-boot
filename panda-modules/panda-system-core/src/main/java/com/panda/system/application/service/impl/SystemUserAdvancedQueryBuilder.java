package com.panda.system.application.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.common.query.AdvancedQuery;
import com.panda.system.domain.dto.user.QuerySystemUserDTO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

import static com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import static com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import static com.panda.system.domain.entity.table.SystemUsersTableDef.SYSTEM_USERS;

/**
 * 用户列表的高级查询字段白名单。
 */
@Component
public class SystemUserAdvancedQueryBuilder {
    static final int MAX_TEXT_LENGTH = AdvancedQueryBuilder.MAX_TEXT_LENGTH;

    private static final Map<String, FieldSpec> FIELDS = Map.of(
            "username", new FieldSpec(SYSTEM_USERS.USERNAME, FieldType.TEXT),
            "realName", new FieldSpec(SYSTEM_USERS.REAL_NAME, FieldType.TEXT),
            "mobile", new FieldSpec(SYSTEM_USERS.MOBILE, FieldType.TEXT),
            "email", new FieldSpec(SYSTEM_USERS.EMAIL, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_USERS.STATUS, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_USERS.CREATE_TIME, FieldType.DATETIME),
            "loginTime", new FieldSpec(SYSTEM_USERS.LOGIN_TIME, FieldType.DATETIME)
    );

    public record FilterField(String field, FieldType type) {}

    public List<FilterField> filterFields() {
        return FIELDS.entrySet().stream()
                .map(entry -> new FilterField(entry.getKey(), entry.getValue().type()))
                .toList();
    }

    public QueryWrapper apply(QueryWrapper wrapper, AdvancedQuery advancedQuery) {
        return AdvancedQueryBuilder.apply(wrapper, advancedQuery, FIELDS);
    }

    /** 兼容原有按组调用的签名，避免改动调用方 */
    public QueryWrapper apply(QueryWrapper wrapper, QuerySystemUserDTO dto) {
        return apply(wrapper, dto == null ? null : dto.getAdvancedQuery());
    }
}
