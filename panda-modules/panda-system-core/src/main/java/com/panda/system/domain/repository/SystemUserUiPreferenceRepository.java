package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.entity.SystemUserUiPreference;

/**
 * 用户界面偏好仓储契约。
 */
public interface SystemUserUiPreferenceRepository extends Repository<SystemUserUiPreference> {

    SystemUserUiPreference findByUserId(Long userId);
}
