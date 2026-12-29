package com.panda.system.application.service.impl;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.panda.common.constant.CommonConstant;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ExcelUtils;
import com.panda.common.util.ThrowUtil;
import com.panda.system.api.config.ProductNamespaceConfigReader;
import com.panda.system.domain.dto.config.AddSystemConfigDTO;
import com.panda.system.domain.dto.config.QuerySystemConfigDTO;
import com.panda.system.domain.dto.config.UpdateSystemConfigDTO;
import com.panda.system.domain.convert.SystemConfigConvert;
import com.panda.system.domain.entity.SystemConfig;
import com.panda.system.domain.vo.config.FindSystemConfigVO;
import com.panda.system.domain.vo.config.QuerySystemConfigVO;
import com.panda.system.infrastructure.persistence.mapper.SystemConfigMapper;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemConfigService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.panda.system.domain.entity.table.SystemConfigTableDef.SYSTEM_CONFIG;

/**
 * 系统配置表读写实现。
 *
 * <p>读取路径接入统一缓存服务（Caffeine L1 + Redis L2 + 回源），配置项因此纳入缓存监控
 * 并可由缓存管理端清理；写入成功后按 key 驱逐并广播，保证多实例一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl extends ServiceImpl<SystemConfigMapper, SystemConfig>
        implements SystemConfigService, ProductNamespaceConfigReader {

    /** 配置列表允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> CONFIG_ADVANCED_FIELDS = Map.of(
            "configGroup", new FieldSpec(SYSTEM_CONFIG.CONFIG_GROUP, FieldType.TEXT),
            "configKey", new FieldSpec(SYSTEM_CONFIG.CONFIG_KEY, FieldType.TEXT),
            "configValue", new FieldSpec(SYSTEM_CONFIG.CONFIG_VALUE, FieldType.TEXT),
            "description", new FieldSpec(SYSTEM_CONFIG.DESCRIPTION, FieldType.TEXT),
            "createTime", new FieldSpec(SYSTEM_CONFIG.CREATE_TIME, FieldType.DATETIME),
            "updateTime", new FieldSpec(SYSTEM_CONFIG.UPDATE_TIME, FieldType.DATETIME)
    );

    private final SystemConfigMapper systemConfigMapper;
    private final SystemCacheService systemCacheService;

    @Override
    public String getString(String key, String fallback) {
        if (key == null || key.isBlank()) {
            return fallback;
        }
        try {
            String value = systemCacheService.getOrLoad(SystemBusinessCacheTypes.CONFIG_VALUE, key,
                    () -> find(key).orElse(null));
            return value != null && !value.isBlank() ? value : fallback;
        } catch (RuntimeException exception) {
            // 配置表/缓存不可用不得阻断主流程：回退默认值，恢复后自动重试。
            log.warn("读取系统配置失败，使用默认值: key={}", key, exception);
            return fallback;
        }
    }

    @Override
    public Optional<String> findProductNamespace() {
        return find(PRODUCT_NAMESPACE);
    }

    @Override
    public Optional<String> find(String key) {
        SystemConfig config = systemConfigMapper.selectOneByQuery(
                QueryWrapper.create().where(SYSTEM_CONFIG.CONFIG_KEY.eq(key)));
        return Optional.ofNullable(config).map(SystemConfig::getConfigValue);
    }

    @Override
    public void updateValue(String key, String value, String description) {
        SystemConfig existing = systemConfigMapper.selectOneByQuery(
                QueryWrapper.create().where(SYSTEM_CONFIG.CONFIG_KEY.eq(key)));
        if (existing == null) {
            systemConfigMapper.insert(SystemConfig.builder()
                    .configKey(key)
                    .configValue(value)
                    .description(description)
                    .build());
        } else {
            existing.setConfigValue(value);
            if (description != null && !description.isBlank()) {
                existing.setDescription(description);
            }
            systemConfigMapper.update(existing);
        }
        evictQuietly(key);
    }

    // ==================== 管理端：分页 / 详情 / 增删改 / 导出 ====================

    @Override
    public List<String> listGroups() {
        return listAs(QueryWrapper.create()
                        .select(SYSTEM_CONFIG.CONFIG_GROUP)
                        .where(SYSTEM_CONFIG.CONFIG_GROUP.isNotNull())
                        .groupBy(SYSTEM_CONFIG.CONFIG_GROUP)
                        .orderBy(SYSTEM_CONFIG.CONFIG_GROUP, true),
                String.class);
    }

    @Override
    public PageResult<QuerySystemConfigVO> pageConfigs(QuerySystemConfigDTO querySystemConfigDTO) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_CONFIG.CONFIG_GROUP.eq(querySystemConfigDTO.getConfigGroup())
                        .when(StrUtil.isNotBlank(querySystemConfigDTO.getConfigGroup())))
                .and(SYSTEM_CONFIG.CONFIG_KEY.like(querySystemConfigDTO.getConfigKey())
                        .when(StrUtil.isNotBlank(querySystemConfigDTO.getConfigKey())))
                .and(SYSTEM_CONFIG.DESCRIPTION.like(querySystemConfigDTO.getDescription())
                        .when(StrUtil.isNotBlank(querySystemConfigDTO.getDescription())))
                .orderBy(SYSTEM_CONFIG.ID, true);
        AdvancedQueryBuilder.apply(queryWrapper, querySystemConfigDTO.getAdvancedQuery(), CONFIG_ADVANCED_FIELDS);
        Page<SystemConfig> page = page(new Page<>(querySystemConfigDTO.getPageNo(), querySystemConfigDTO.getPageSize()), queryWrapper);
        List<QuerySystemConfigVO> records = page.getRecords().stream().map(this::toQueryVO).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public FindSystemConfigVO getConfig(Long id) {
        return toFindVO(getRequiredConfig(id));
    }

    @Override
    public Boolean createConfig(AddSystemConfigDTO addSystemConfigDTO) {
        ThrowUtil.throwIf(exists(SYSTEM_CONFIG.CONFIG_KEY.eq(addSystemConfigDTO.getConfigKey())), "配置键已存在");
        SystemConfig config = SystemConfigConvert.INSTANCE.toEntity(addSystemConfigDTO);
        if (StrUtil.isBlank(config.getConfigGroup())) {
            config.setConfigGroup(DEFAULT_GROUP);
        }
        return save(config);
    }

    @Override
    public Boolean updateConfig(Long id, UpdateSystemConfigDTO updateSystemConfigDTO) {
        SystemConfig existing = getRequiredConfig(id);
        SystemConfig config = SystemConfigConvert.INSTANCE.toEntity(updateSystemConfigDTO);
        config.setId(id);
        config.setConfigKey(existing.getConfigKey());
        if (StrUtil.isBlank(updateSystemConfigDTO.getConfigGroup())) {
            // 未提交分组时保留原分组，updateById 忽略 null 字段
            config.setConfigGroup(null);
        }
        boolean updated = updateById(config);
        if (updated) {
            evictQuietly(existing.getConfigKey());
        }
        return updated;
    }

    @Override
    public Boolean deleteConfig(Long id) {
        SystemConfig config = getRequiredConfig(id);
        boolean removed = removeById(id);
        if (removed) {
            evictQuietly(config.getConfigKey());
        }
        return removed;
    }

    @Override
    public Boolean deleteConfigs(List<Long> ids) {
        List<Long> distinctIds = CollectionUtils.normalizeBatchIds(ids);
        List<SystemConfig> configs = listByIds(distinctIds);
        ThrowUtil.throwIf(configs.size() != distinctIds.size(), "配置不存在！");
        boolean removed = removeByIds(distinctIds);
        if (removed) {
            configs.forEach(config -> evictQuietly(config.getConfigKey()));
        }
        return removed;
    }

    @Override
    public void exportExcel(HttpServletResponse response, QuerySystemConfigDTO querySystemConfigDTO) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_CONFIG.CONFIG_GROUP.eq(querySystemConfigDTO.getConfigGroup())
                        .when(StrUtil.isNotBlank(querySystemConfigDTO.getConfigGroup())))
                .and(SYSTEM_CONFIG.CONFIG_KEY.like(querySystemConfigDTO.getConfigKey())
                        .when(StrUtil.isNotBlank(querySystemConfigDTO.getConfigKey())))
                .and(SYSTEM_CONFIG.DESCRIPTION.like(querySystemConfigDTO.getDescription())
                        .when(StrUtil.isNotBlank(querySystemConfigDTO.getDescription())))
                .orderBy(SYSTEM_CONFIG.ID, true)
                .limit(CommonConstant.MAX_EXPORT_ROWS);
        List<QuerySystemConfigVO> exportList = list(queryWrapper).stream().map(this::toQueryVO).toList();
        try {
            ExcelUtils.write(response, "系统配置.xlsx", "系统配置", QuerySystemConfigVO.class, exportList);
        } catch (Exception e) {
            log.error("导出系统配置失败", e);
            throw new BusinessException("导出系统配置失败！");
        }
    }

    private SystemConfig getRequiredConfig(Long id) {
        SystemConfig config = getById(id);
        ThrowUtil.requireNonNull(config, "配置不存在！");
        return config;
    }

    private QuerySystemConfigVO toQueryVO(SystemConfig config) {
        QuerySystemConfigVO vo = SystemConfigConvert.INSTANCE.toQueryVO(config);
        vo.setConfigId(config.getId());
        return vo;
    }

    private FindSystemConfigVO toFindVO(SystemConfig config) {
        FindSystemConfigVO vo = SystemConfigConvert.INSTANCE.toFindVO(config);
        vo.setConfigId(config.getId());
        return vo;
    }

    private void evictQuietly(String key) {
        try {
            systemCacheService.evict(SystemBusinessCacheTypes.CONFIG_VALUE, key);
        } catch (RuntimeException exception) {
            // 写入已成功，驱逐失败不应把成功操作变成失败响应；其余实例靠 TTL 收敛。
            log.error("系统配置缓存失效失败(不影响已提交写入): key={}", key, exception);
        }
    }
}
