package com.panda.system.application.service.impl;

import cn.hutool.core.util.StrUtil;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.application.service.DictCacheService;
import com.panda.system.application.service.DictLookupService;
import com.panda.common.util.ThrowUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 数据字典查询门面实现。
 */
@Service
@RequiredArgsConstructor
public class DictLookupServiceImpl implements DictLookupService {

    private final DictCacheService dictCacheService;

    @Override
    public boolean existsEnabledValue(String typeCode, Object value) {
        if (StrUtil.isBlank(typeCode) || isBlankValue(value)) {
            return false;
        }
        String valueText = String.valueOf(value);
        return dictCacheService.getDictDataList(typeCode).stream()
                .anyMatch(dictData -> StrUtil.equals(dictData.getValue(), valueText));
    }

    @Override
    public void requireEnabledValue(String typeCode, Object value, String fieldName) {
        String name = StrUtil.blankToDefault(fieldName, "字典值");
        ThrowUtil.throwIf(StrUtil.isBlank(typeCode), name + "缺少字典类型编码！");
        ThrowUtil.throwIf(isBlankValue(value), name + "不能为空！");
        ThrowUtil.throwIf(!existsEnabledValue(typeCode, value), name + "不在启用字典范围内！");
    }

    @Override
    public String labelOf(String typeCode, Object value) {
        if (StrUtil.isBlank(typeCode) || isBlankValue(value)) {
            return null;
        }
        return dictCacheService.parseDictDataLabel(typeCode, String.valueOf(value));
    }

    @Override
    public String valueOf(String typeCode, String label) {
        if (StrUtil.isBlank(typeCode) || StrUtil.isBlank(label)) {
            return null;
        }
        return dictCacheService.parseDictDataValue(typeCode, label);
    }

    @Override
    public List<DictDataVO> listEnabled(String typeCode) {
        if (StrUtil.isBlank(typeCode)) {
            return List.of();
        }
        return dictCacheService.getDictDataList(typeCode);
    }

    private static boolean isBlankValue(Object value) {
        return value == null || value instanceof CharSequence text && StrUtil.isBlank(text);
    }
}
