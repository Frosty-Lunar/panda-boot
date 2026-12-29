package com.panda.system.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.system.domain.entity.SystemUserViewTemplate;
import org.apache.ibatis.annotations.Mapper;

import static com.panda.system.domain.entity.table.SystemUserViewTemplateTableDef.SYSTEM_USER_VIEW_TEMPLATE;

@Mapper
public interface SystemUserViewTemplateMapper extends BaseMapper<SystemUserViewTemplate> {
    default SystemUserViewTemplate findByUserAndPage(Long userId, String pageKey) {
        if (userId == null || pageKey == null) {
            return null;
        }
        return selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_VIEW_TEMPLATE.USER_ID.eq(userId))
                .and(SYSTEM_USER_VIEW_TEMPLATE.PAGE_KEY.eq(pageKey)));
    }

    default int deleteByUserAndPage(Long userId, String pageKey) {
        if (userId == null || pageKey == null) {
            return 0;
        }
        return deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_VIEW_TEMPLATE.USER_ID.eq(userId))
                .and(SYSTEM_USER_VIEW_TEMPLATE.PAGE_KEY.eq(pageKey)));
    }
}
