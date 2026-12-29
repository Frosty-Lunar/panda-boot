package com.panda.file.application.service;

import com.panda.common.entity.PageResult;
import com.panda.file.domain.dto.oss.AddSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.QuerySystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigDTO;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.domain.vo.oss.FindSystemOssConfigVO;
import com.panda.file.domain.vo.oss.LocalDirBrowseVO;
import com.panda.file.domain.vo.oss.QuerySystemOssConfigVO;
import com.mybatisflex.core.service.IService;

import java.time.LocalDateTime;
import java.util.List;

public interface SystemOssConfigService extends IService<SystemOssConfig> {

    String STORAGE_TYPE_S3_COMPATIBLE = "S3_COMPATIBLE";
    String STORAGE_TYPE_LOCAL_FILESYSTEM = "LOCAL_FILESYSTEM";
    Long DEFAULT_LOCAL_CONFIG_ID = 2026080900501L;
    String DEFAULT_LOCAL_CONFIG_NAME = "本地文件存储";
    Integer STATUS_ENABLED = 0;
    Integer STATUS_DISABLED = 1;
    Integer HEALTH_UNKNOWN = 0;
    Integer HEALTH_AVAILABLE = 1;
    Integer HEALTH_UNAVAILABLE = 2;

    PageResult<QuerySystemOssConfigVO> pageOssConfigs(QuerySystemOssConfigDTO dto);

    FindSystemOssConfigVO getOssConfig(Long id);

    Boolean createOssConfig(AddSystemOssConfigDTO dto);

    Boolean updateOssConfig(Long id, UpdateSystemOssConfigDTO dto);

    Boolean deleteOssConfig(Long id);

    Boolean updateOssConfigStatus(Long id, Integer status);

    SystemOssConfig getActiveConfig();

    void initializeDefaultLocalStorage(String localRootPath);

    List<SystemOssConfig> listEnabledConfigs();

    List<SystemOssConfig> listAllConfigs();

    SystemOssConfig getAvailableConfig(Long id);

    Boolean updateHealthSuccess(Long id, LocalDateTime checkTime);

    Boolean updateHealthFailure(Long id, String errorMessage, LocalDateTime checkTime);

    /**
     * 服务器目录浏览:path 为空时列出文件系统根驱动器,否则列出该目录下的子目录。
     * 仅返回存在且可读的目录,供本地存储根目录选择使用。
     */
    LocalDirBrowseVO listLocalDirectories(String path);
}