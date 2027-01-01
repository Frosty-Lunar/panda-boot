package com.panda.system.infrastructure.persistence.repository;

import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemUserViewTemplateAssembler;
import com.panda.system.domain.entity.SystemUserViewTemplate;
import com.panda.system.domain.repository.SystemUserViewTemplateRepository;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserViewTemplateDO;
import com.panda.system.infrastructure.persistence.mapper.SystemUserViewTemplateMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserViewTemplateDOTableDef.SYSTEM_USER_VIEW_TEMPLATE_DO;

/**
 * 用户页面视图模板仓储实现。
 */
@Repository
public class SystemUserViewTemplateRepositoryImpl
        extends AbstractRepositoryImpl<SystemUserViewTemplate, SystemUserViewTemplateDO, SystemUserViewTemplateMapper>
        implements SystemUserViewTemplateRepository {

    public SystemUserViewTemplateRepositoryImpl(SystemUserViewTemplateMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemUserViewTemplateDO toDO(SystemUserViewTemplate entity) {
        return SystemUserViewTemplateAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemUserViewTemplate toEntity(SystemUserViewTemplateDO dataObject) {
        return SystemUserViewTemplateAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public SystemUserViewTemplate findByUserAndPage(Long userId, String pageKey) {
        SystemUserViewTemplateDO dataObject = mapper.selectOneByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_VIEW_TEMPLATE_DO.USER_ID.eq(userId)
                        .and(SYSTEM_USER_VIEW_TEMPLATE_DO.PAGE_KEY.eq(pageKey))));
        return dataObject == null ? null : toEntity(dataObject);
    }

    @Override
    public int deleteByUserAndPage(Long userId, String pageKey) {
        return mapper.deleteByQuery(QueryWrapper.create()
                .where(SYSTEM_USER_VIEW_TEMPLATE_DO.USER_ID.eq(userId)
                        .and(SYSTEM_USER_VIEW_TEMPLATE_DO.PAGE_KEY.eq(pageKey))));
    }
}
