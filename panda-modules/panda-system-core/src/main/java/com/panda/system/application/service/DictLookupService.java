package com.panda.system.application.service;

import com.panda.system.domain.vo.dict.DictDataVO;

import java.util.List;

/**
 * 数据字典查询门面。
 * <p>统一复用 {@link DictCacheService}，避免业务层重复查询字典表。</p>
 */
public interface DictLookupService {

    boolean existsEnabledValue(String typeCode, Object value);

    void requireEnabledValue(String typeCode, Object value, String fieldName);

    String labelOf(String typeCode, Object value);

    String valueOf(String typeCode, String label);

    List<DictDataVO> listEnabled(String typeCode);
}
