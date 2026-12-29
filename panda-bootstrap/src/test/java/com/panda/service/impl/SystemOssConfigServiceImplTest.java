package com.panda.service.impl;

import com.panda.file.application.service.impl.SystemOssConfigServiceImpl;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.dto.oss.AddSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.QuerySystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigDTO;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.domain.vo.oss.FindSystemOssConfigVO;
import com.panda.file.domain.vo.oss.QuerySystemOssConfigVO;
import com.panda.file.mapper.SystemOssConfigMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.query.QueryCondition;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SystemOssConfigServiceImplTest {

    @Test
    void pageAndDetailExposeOnlySecretConfiguredFlag() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.stored = enabledConfig(10L, "primary", 10);
        service.stored.setAccessKeySecret("plain-secret-value");

        FindSystemOssConfigVO detail = service.getOssConfig(10L);
        PageResult<QuerySystemOssConfigVO> page = service.pageOssConfigs(new QuerySystemOssConfigDTO());

        assertTrue(detail.getSecretConfigured());
        assertTrue(page.getRecords().getFirst().getSecretConfigured());
        assertFalse(hasField(FindSystemOssConfigVO.class, "accessKeySecret"));
        assertFalse(hasField(QuerySystemOssConfigVO.class, "accessKeySecret"));
    }

    @Test
    void updateWithBlankSecretKeepsExistingSecretValue() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.stored = enabledConfig(11L, "old", 10);
        service.stored.setAccessKeySecret("existing-secret");

        assertTrue(service.updateOssConfig(11L, updateDto("renamed", "   ")));

        assertEquals("existing-secret", service.updated.getAccessKeySecret());
        assertEquals("renamed", service.updated.getName());
        assertEquals("upload", service.updated.getPathPrefix());
    }

    @Test
    void createConvertsConcurrentNameConflictToBusinessException() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.saveDuplicate = true;

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.createOssConfig(addDto("primary")));

        assertEquals("存储配置名称已存在！", exception.getMessage());
    }

    @Test
    void updateConvertsConcurrentNameConflictToBusinessException() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.stored = enabledConfig(12L, "primary", 10);
        service.updateDuplicate = true;

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.updateOssConfig(12L, updateDto("renamed", "   ")));

        assertEquals("存储配置名称已存在！", exception.getMessage());
    }

    @Test
    void updateNormalizesObjectStorageUrlsAndAllowsPrivateMinioEndpoint() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.stored = enabledConfig(12L, "primary", 10);
        UpdateSystemOssConfigDTO dto = updateDto("renamed", "   ");
        dto.setEndpoint(" http://127.0.0.1:9000/minio/ ");
        dto.setPublicBaseUrl(" https://cdn.example.com/files/ ");

        assertTrue(service.updateOssConfig(12L, dto));

        assertEquals("http://127.0.0.1:9000/minio", service.updated.getEndpoint());
        assertEquals("https://cdn.example.com/files", service.updated.getPublicBaseUrl());
    }

    @Test
    void updateRejectsCredentialBearingObjectStorageEndpoint() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.stored = enabledConfig(12L, "primary", 10);
        UpdateSystemOssConfigDTO dto = updateDto("renamed", "   ");
        dto.setEndpoint("https://access:secret@oss.example.com");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.updateOssConfig(12L, dto));

        assertEquals("对象存储 Endpoint必须包含主机且不能包含用户信息！", exception.getMessage());
    }

    @Test
    void updateRejectsPathPrefixThatWouldMakeUploadsFailLater() {
        CapturingSystemOssConfigService service = new CapturingSystemOssConfigService();
        service.stored = enabledConfig(12L, "primary", 10);
        UpdateSystemOssConfigDTO dto = updateDto("renamed", "   ");
        dto.setPathPrefix("upload/../private");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.updateOssConfig(12L, dto));

        assertEquals("对象存储路径前缀非法", exception.getMessage());
    }
    @Test
    void updateHealthSuccessUsesAtomicMapperUpdate() {
        SystemOssConfigServiceImpl service = new SystemOssConfigServiceImpl();
        SystemOssConfigMapper mapper = mock(SystemOssConfigMapper.class);
        LocalDateTime checkTime = LocalDateTime.of(2026, 7, 5, 10, 30);
        ReflectionTestUtils.setField(service, "mapper", mapper);
        when(mapper.markHealthSuccess(12L, checkTime, SystemOssConfigServiceImpl.HEALTH_AVAILABLE)).thenReturn(1);

        assertTrue(service.updateHealthSuccess(12L, checkTime));
        verify(mapper).markHealthSuccess(12L, checkTime, SystemOssConfigServiceImpl.HEALTH_AVAILABLE);
    }

    @Test
    void updateHealthFailureUsesAtomicIncrementAndSanitizesSecretLikeTokens() {
        SystemOssConfigServiceImpl service = new SystemOssConfigServiceImpl();
        SystemOssConfigMapper mapper = mock(SystemOssConfigMapper.class);
        LocalDateTime checkTime = LocalDateTime.of(2026, 7, 5, 11, 0);
        ReflectionTestUtils.setField(service, "mapper", mapper);
        String source = "secret: top token=raw credential: leaked https://oss.example.com/object?signature=signed=leaked";
        String expected = "secret=*** token=*** credential=*** https://oss.example.com/object";
        when(mapper.markHealthFailure(
                eq(13L), eq(checkTime), eq(SystemOssConfigServiceImpl.HEALTH_UNAVAILABLE), eq(expected))).thenReturn(1);

        assertTrue(service.updateHealthFailure(13L, source, checkTime));
        verify(mapper).markHealthFailure(13L, checkTime,
                SystemOssConfigServiceImpl.HEALTH_UNAVAILABLE, expected);
    }

    private static AddSystemOssConfigDTO addDto(String name) {
        return AddSystemOssConfigDTO.builder()
                .name(name)
                .storageType(SystemOssConfigServiceImpl.STORAGE_TYPE_S3_COMPATIBLE)
                .endpoint("https://oss.example.com")
                .region("us-east-1")
                .accessKeyId("access-key")
                .accessKeySecret("secret")
                .bucketName("bucket")
                .pathPrefix("upload")
                .pathStyleAccessEnabled(true)
                .priority(10)
                .status(SystemOssConfigServiceImpl.STATUS_ENABLED)
                .build();
    }

    private static UpdateSystemOssConfigDTO updateDto(String name, String accessKeySecret) {
        return UpdateSystemOssConfigDTO.builder()
                .name(name)
                .storageType(SystemOssConfigServiceImpl.STORAGE_TYPE_S3_COMPATIBLE)
                .endpoint("https://oss.example.com")
                .region("us-east-1")
                .accessKeyId("access-key")
                .accessKeySecret(accessKeySecret)
                .bucketName("bucket")
                .pathPrefix("/upload/")
                .pathStyleAccessEnabled(true)
                .priority(10)
                .status(SystemOssConfigServiceImpl.STATUS_ENABLED)
                .build();
    }

    private static SystemOssConfig enabledConfig(Long id, String name, int priority) {
        SystemOssConfig config = new SystemOssConfig();
        config.setId(id);
        config.setName(name);
        config.setStorageType(SystemOssConfigServiceImpl.STORAGE_TYPE_S3_COMPATIBLE);
        config.setEndpoint("https://oss.example.com");
        config.setRegion("us-east-1");
        config.setAccessKeyId("access-key");
        config.setAccessKeySecret("secret");
        config.setBucketName("bucket");
        config.setPathPrefix("upload");
        config.setPathStyleAccessEnabled(true);
        config.setPriority(priority);
        config.setStatus(SystemOssConfigServiceImpl.STATUS_ENABLED);
        config.setHealthStatus(SystemOssConfigServiceImpl.HEALTH_AVAILABLE);
        config.setFailureCount(0);
        return config;
    }

    private static boolean hasField(Class<?> type, String fieldName) {
        Class<?> current = type;
        while (current != null) {
            for (var field : current.getDeclaredFields()) {
                if (field.getName().equals(fieldName)) {
                    return true;
                }
            }
            current = current.getSuperclass();
        }
        return false;
    }

    private static final class CapturingSystemOssConfigService extends SystemOssConfigServiceImpl {
        private final SystemOssConfigMapper ossConfigMapper = mock(SystemOssConfigMapper.class);
        private SystemOssConfig stored;
        private SystemOssConfig updated;
        private boolean saveDuplicate;
        private boolean updateDuplicate;

        private CapturingSystemOssConfigService() {
            super();
            // 实现的 update 流程走 getMapper().selectByIdForUpdate/updateConfiguration，
            // 用反射把 mock mapper 注入 MyBatis-Flex 的 mapper 字段
            ReflectionTestUtils.setField(this, "mapper", ossConfigMapper);
            when(ossConfigMapper.selectByIdForUpdate(any(Long.class))).thenAnswer(invocation -> {
                Long id = invocation.getArgument(0);
                return stored != null && stored.getId().equals(id) ? stored : null;
            });
            when(ossConfigMapper.updateConfiguration(any(SystemOssConfig.class))).thenAnswer(invocation -> {
                if (updateDuplicate) {
                    throw new DuplicateKeyException("uk_system_oss_config_name");
                }
                this.updated = invocation.getArgument(0);
                return 1;
            });
        }

        @Override
        public SystemOssConfig getById(Serializable id) {
            return stored != null && stored.getId().equals(id) ? stored : null;
        }

        @Override
        public Page<SystemOssConfig> page(Page<SystemOssConfig> page, QueryWrapper queryWrapper) {
            Page<SystemOssConfig> result = new Page<>(page.getPageNumber(), page.getPageSize());
            result.setRecords(List.of(stored));
            result.setTotalRow(1);
            return result;
        }

        public boolean exists(QueryCondition queryCondition) {
            return false;
        }

        @Override
        public boolean save(SystemOssConfig entity) {
            if (saveDuplicate) {
                throw new DuplicateKeyException("uk_system_oss_config_name");
            }
            this.stored = entity;
            return true;
        }
    }
}
