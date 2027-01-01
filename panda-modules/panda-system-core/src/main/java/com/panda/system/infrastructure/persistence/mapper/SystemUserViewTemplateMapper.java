package com.panda.system.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserViewTemplateDO;
import org.apache.ibatis.annotations.Mapper;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserViewTemplateDOTableDef.SYSTEM_USER_VIEW_TEMPLATE_DO;

@Mapper
public interface SystemUserViewTemplateMapper extends BaseMapper<SystemUserViewTemplateDO> {
    default SystemUserViewTemplateDO findByUserAndPage(Long userId, String pageKey) {
        if (userId == null || pageKey == null) {
            return null;
        }
        return selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_VIEW_TEMPLATE_DO.USER_ID.eq(userId))
                .and(SYSTEM_USER_VIEW_TEMPLATE_DO.PAGE_KEY.eq(pageKey)));
    }

    default int deleteByUserAndPage(Long userId, String pageKey) {
        if (userId == null || pageKey == null) {
            return 0;
        }
        return deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_VIEW_TEMPLATE_DO.USER_ID.eq(userId))
                .and(SYSTEM_USER_VIEW_TEMPLATE_DO.PAGE_KEY.eq(pageKey)));
    }
}
