package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.config.AddSystemConfigDTO;
import com.panda.system.domain.dto.config.QuerySystemConfigDTO;
import com.panda.system.domain.dto.config.UpdateSystemConfigDTO;
import com.panda.system.domain.vo.config.FindSystemConfigVO;
import com.panda.system.domain.vo.config.QuerySystemConfigVO;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;
import java.util.Optional;

/**
 * 系统配置表（system_config）读写边界。
 *
 * <p>承载需要"统一出口"的配置项（如产品命名空间前缀），避免同类配置在多个文件或
 * 多个常量中分别维护。读取路径走统一缓存，管理端写入成功后按 key 驱逐并广播。</p>
 */
public interface SystemConfigService {

    /**
     * 产品级 Redis 命名空间配置键：业务缓存/状态/认证/会话前缀统一由此派生。
     */
    String PRODUCT_NAMESPACE = "product.namespace";

    /**
     * 缺省配置分组：未显式指定分组的配置项归入该组。
     */
    String DEFAULT_GROUP = "default";

    /**
     * 读取配置值；配置缺失或数据源暂不可用时返回 {@code fallback}，不抛出异常。
     */
    String getString(String key, String fallback);

    Optional<String> find(String key);

    /**
     * 更新（不存在则新增）配置项，并同步刷新进程内缓存。
     */
    void updateValue(String key, String value, String description);

    // ==================== 管理端 ====================

    /**
     * 现有配置分组列表（去重、按名称排序），供管理端下拉筛选与表单建议。
     */
    List<String> listGroups();

    PageResult<QuerySystemConfigVO> pageConfigs(QuerySystemConfigDTO querySystemConfigDTO);

    FindSystemConfigVO getConfig(Long id);

    Boolean createConfig(AddSystemConfigDTO addSystemConfigDTO);

    Boolean updateConfig(Long id, UpdateSystemConfigDTO updateSystemConfigDTO);

    Boolean deleteConfig(Long id);

    Boolean deleteConfigs(List<Long> ids);

    void exportExcel(HttpServletResponse response, QuerySystemConfigDTO querySystemConfigDTO);
}
