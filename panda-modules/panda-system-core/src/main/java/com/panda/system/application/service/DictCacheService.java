package com.panda.system.application.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.system.domain.repository.SystemDictItemRepository;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.panda.common.util.CollectionUtils.convertList;

/**
 * 字典缓存服务
 * <p>委托 SystemCacheService 管理 Redis 缓存</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DictCacheService implements com.panda.common.util.ExcelDictionaryProvider {

    private final SystemDictItemRepository systemDictItemRepository;
    private final SystemCacheService systemCacheService;

    // ==================== Read ====================

    public List<DictDataVO> getDictDataList(String typeCode) {
        if (StrUtil.isBlank(typeCode)) return Collections.emptyList();
        return systemCacheService.getOrLoad(
                SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_CODE, typeCode,
                () -> loadFromDatabaseByTypeCode(typeCode),
                CacheConstant.CACHE_TTL_EXTRA_LONG,
                items -> isCompleteDictDataList(items, typeCode, null)
        );
    }

    public List<DictDataVO> getDictDataList(Long dictTypeId) {
        if (dictTypeId == null) return Collections.emptyList();
        return systemCacheService.getOrLoad(
                SystemBusinessCacheTypes.DICT_ITEM_LIST_BY_TYPE_ID, String.valueOf(dictTypeId),
                () -> loadFromDatabaseByTypeId(dictTypeId),
                CacheConstant.CACHE_TTL_EXTRA_LONG,
                items -> isCompleteDictDataList(items, null, dictTypeId)
        );
    }

    public List<QueryAllSystemDictVO> getAllEnabledDictItems() {
        return systemCacheService.getOrLoad(
                SystemBusinessCacheTypes.DICT_ITEM_ALL_ENABLED, CacheConstant.CACHE_KEY_ALL,
                this::loadAllEnabledFromDatabase,
                CacheConstant.CACHE_TTL_EXTRA_LONG,
                this::isCompleteAllEnabledDictItems
        );
    }

    public FindSystemDictItemVO getDictItemCache(Long id) {
        if (id == null) return null;
        return systemCacheService.getOrLoad(
                SystemBusinessCacheTypes.DICT_ITEM_INFO, String.valueOf(id),
                () -> systemDictItemRepository.findDetailById(id),
                CacheConstant.CACHE_TTL_EXTRA_LONG
        );
    }

    public List<QueryAllSystemDictVO> getDictItemsByTypeCodes(List<String> typeCodes) {
        if (CollUtil.isEmpty(typeCodes)) return Collections.emptyList();

        LinkedHashSet<String> normalizedTypeCodes = typeCodes.stream()
                .filter(StrUtil::isNotBlank)
                .map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (normalizedTypeCodes.isEmpty()) return Collections.emptyList();

        Map<String, List<QueryAllSystemDictVO>> itemsByTypeCode = getAllEnabledDictItems().stream()
                .filter(item -> normalizedTypeCodes.contains(item.getTypeCode()))
                .collect(Collectors.groupingBy(
                        QueryAllSystemDictVO::getTypeCode,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        return normalizedTypeCodes.stream()
                .flatMap(typeCode -> itemsByTypeCode.getOrDefault(typeCode, Collections.emptyList()).stream())
                .toList();
    }

    public List<String> getDictDataLabelList(String typeCode) {
        return convertList(getDictDataList(typeCode), DictDataVO::getLabelZhCn);
    }

    public String parseDictDataLabel(String typeCode, String value) {
        return getDictDataList(typeCode).stream()
                .filter(d -> StrUtil.equals(d.getValue(), value))
                .map(DictDataVO::getLabelZhCn)
                .findFirst()
                .orElse(null);
    }

    public String parseDictDataValue(String typeCode, String label) {
        return getDictDataList(typeCode).stream()
                .filter(d -> StrUtil.equals(d.getLabelZhCn(), label) || StrUtil.equals(d.getLabelEn(), label))
                .map(DictDataVO::getValue)
                .findFirst()
                .orElse(null);
    }


    // ==================== DB Load ====================

    private List<DictDataVO> loadFromDatabaseByTypeCode(String typeCode) {
        List<DictDataVO> dictItems = systemDictItemRepository.listEnabledByTypeCode(typeCode);
        if (CollUtil.isEmpty(dictItems)) {
            log.warn("未找到字典数据: typeCode={}", typeCode);
            return Collections.emptyList();
        }
        return dictItems;
    }

    private List<DictDataVO> loadFromDatabaseByTypeId(Long dictTypeId) {
        List<DictDataVO> dictItems = systemDictItemRepository.listEnabledByTypeId(dictTypeId);
        if (CollUtil.isEmpty(dictItems)) {
            log.warn("未找到字典数据: dictTypeId={}", dictTypeId);
            return Collections.emptyList();
        }
        return dictItems;
    }

    private List<QueryAllSystemDictVO> loadAllEnabledFromDatabase() {
        List<QueryAllSystemDictVO> dictItems = systemDictItemRepository.listAllEnabledWithType();
        return CollUtil.isEmpty(dictItems) ? Collections.emptyList() : dictItems;
    }

    private boolean isCompleteDictDataList(List<DictDataVO> items, String expectedTypeCode, Long expectedTypeId) {
        return items != null && items.stream().allMatch(item -> item != null
                && item.getDictItemId() != null
                && item.getDictTypeId() != null
                && StrUtil.isNotBlank(item.getTypeCode())
                && StrUtil.isNotBlank(item.getValue())
                && StrUtil.isNotBlank(item.getLabelZhCn())
                && StrUtil.isNotBlank(item.getLabelEn())
                && item.getStatus() != null
                && item.getSort() != null
                && Objects.equals(item.getStatus(), CommonStatusEnum.ENABLE.getStatus())
                && (expectedTypeCode == null || StrUtil.equals(expectedTypeCode, item.getTypeCode()))
                && (expectedTypeId == null || Objects.equals(expectedTypeId, item.getDictTypeId())));
    }

    private boolean isCompleteAllEnabledDictItems(List<QueryAllSystemDictVO> items) {
        return items != null && items.stream().allMatch(item -> item != null
                && item.getDictItemId() != null
                && item.getDictTypeId() != null
                && StrUtil.isNotBlank(item.getTypeCode())
                && StrUtil.isNotBlank(item.getValue())
                && StrUtil.isNotBlank(item.getLabelZhCn())
                && StrUtil.isNotBlank(item.getLabelEn())
                && item.getStatus() != null
                && item.getSort() != null
                && Objects.equals(item.getStatus(), CommonStatusEnum.ENABLE.getStatus()));
    }

    // ==================== Conversion ====================


}
