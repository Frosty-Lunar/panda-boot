package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.entity.SystemUserViewTemplate;

/**
 * 用户页面视图模板仓储契约。
 */
public interface SystemUserViewTemplateRepository extends Repository<SystemUserViewTemplate> {

    SystemUserViewTemplate findByUserAndPage(Long userId, String pageKey);

    int deleteByUserAndPage(Long userId, String pageKey);
}
