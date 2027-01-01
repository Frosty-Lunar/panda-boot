package com.panda.dal.convert;

import com.panda.system.application.assembler.SystemDictTypeAssembler;
import com.panda.system.application.assembler.SystemDictItemAssembler;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.job.application.dto.AddSystemJobDTO;
import com.panda.job.application.dto.UpdateSystemJobDTO;
import com.panda.file.domain.dto.oss.AddSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigDTO;
import com.panda.system.domain.vo.dict.ExportSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.job.application.vo.SystemJobVO;
import com.panda.job.application.vo.SystemJobLogVO;
import com.panda.file.domain.vo.oss.FindSystemOssConfigVO;
import com.panda.file.domain.vo.oss.QuerySystemOssConfigVO;
import com.panda.job.application.assembler.SystemJobAssembler;
import com.panda.job.application.assembler.SystemJobLogAssembler;
import com.panda.file.application.assembler.SystemOssConfigAssembler;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SystemMappingTest {

    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 19, 8, 30);
    private static final LocalDateTime UPDATED = CREATED.plusHours(1);

    @Test
    void typeDtosMapBusinessFieldsWithoutAssigningIdsOrAuditFields() {
        SystemDictType expected = SystemDictType.builder()
                .nameZhCn("性别").nameEn("Gender").typeCode("sys_common_sex")
                .status(1).remark("字典类型备注").build();

        assertThat(SystemDictTypeAssembler.INSTANCE.toEntity(new AddSystemDictTypeDTO(
                "性别", "Gender", "sys_common_sex", 1, "字典类型备注"))).isEqualTo(expected);
        assertThat(SystemDictTypeAssembler.INSTANCE.toEntity(new UpdateSystemDictTypeDTO(
                "性别", "Gender", "sys_common_sex", 1, "字典类型备注"))).isEqualTo(expected);
        assertThat(expected.getId()).isNull();
        assertThat(expected.getCreator()).isNull();
        assertThat(expected.getCreateTime()).isNull();
        assertThat(expected.getUpdater()).isNull();
        assertThat(expected.getUpdateTime()).isNull();
    }

    @Test
    void itemDtosMapBusinessFieldsWithoutUsingTheTypeIdAsTheEntityId() {
        SystemDictItem expected = SystemDictItem.builder()
                .dictTypeId(42L).sort(3).labelZhCn("男").labelEn("Male").value("1")
                .tagType("success").status(0).colorType("primary").cssClass("dict-label")
                .remark("字典项备注").build();

        assertThat(SystemDictItemAssembler.INSTANCE.toEntity(new AddSystemDictItemDTO(
                42L, 3, "男", "Male", "1", "success", 0, "primary", "dict-label", "字典项备注")))
                .isEqualTo(expected);
        assertThat(SystemDictItemAssembler.INSTANCE.toEntity(new UpdateSystemDictItemDTO(
                42L, 3, "男", "Male", "1", "success", 0, "primary", "dict-label", "字典项备注")))
                .isEqualTo(expected);
        assertThat(expected.getId()).isNull();
        assertThat(expected.getCreator()).isNull();
        assertThat(expected.getCreateTime()).isNull();
        assertThat(expected.getUpdater()).isNull();
        assertThat(expected.getUpdateTime()).isNull();
    }

    @Test
    void nullDtoFieldsRemainNullSoTheServiceOwnsDefaults() {
        assertThat(SystemDictTypeAssembler.INSTANCE.toEntity(new AddSystemDictTypeDTO(null, null, null, null, null)))
                .isEqualTo(new SystemDictType());
        assertThat(SystemDictTypeAssembler.INSTANCE.toEntity(new UpdateSystemDictTypeDTO(null, null, null, null, null)))
                .isEqualTo(new SystemDictType());
        assertThat(SystemDictItemAssembler.INSTANCE.toEntity(
                new AddSystemDictItemDTO(null, null, null, null, null, null, null, null, null, null)))
                .isEqualTo(new SystemDictItem());
        assertThat(SystemDictItemAssembler.INSTANCE.toEntity(
                new UpdateSystemDictItemDTO(null, null, null, null, null, null, null, null, null, null)))
                .isEqualTo(new SystemDictItem());
    }

    @Test
    void typeViewsPreserveBusinessAndAuditFieldsAndRenameIds() {
        SystemDictType source = SystemDictType.builder()
                .id(42L).creator(7L).createTime(CREATED).updater(8L).updateTime(UPDATED)
                .nameZhCn("性别").nameEn("Gender").typeCode("sys_common_sex")
                .status(1).remark("字典类型备注").build();

        var query = SystemDictTypeAssembler.INSTANCE.toQueryVO(source);
        assertThat(query.getDictTypeId()).isEqualTo(42L);
        assertThat(query).usingRecursiveComparison().ignoringFields("dictTypeId").isEqualTo(source);
        var detail = SystemDictTypeAssembler.INSTANCE.toFindVO(source);
        assertThat(detail.getDictTypeId()).isEqualTo(42L);
        assertThat(detail).usingRecursiveComparison().ignoringFields("dictTypeId").isEqualTo(source);
        assertThat(SystemDictTypeAssembler.INSTANCE.toSimpleVO(source)).isEqualTo(GetAllSystemDictTypeVO.builder()
                .dictTypeId(42L).nameZhCn("性别").nameEn("Gender").typeCode("sys_common_sex").status(1).build());
        assertThat(SystemDictTypeAssembler.INSTANCE.toExportVO(source)).isEqualTo(ExportSystemDictTypeVO.builder()
                .id(42L).nameZhCn("性别").nameEn("Gender").typeCode("sys_common_sex")
                .status(1).remark("字典类型备注").createTime(CREATED).build());
    }

    @Test
    void itemViewRenamesTheItemIdAndLeavesTypeCodeEnrichmentToTheService() {
        SystemDictItem source = SystemDictItem.builder()
                .id(11L).creator(7L).createTime(CREATED).updater(8L).updateTime(UPDATED)
                .dictTypeId(42L).sort(3).labelZhCn("男").labelEn("Male").value("1")
                .tagType("success").status(0).colorType("primary").cssClass("dict-label")
                .remark("字典项备注").build();

        var result = SystemDictItemAssembler.INSTANCE.toQueryVO(source);
        assertThat(result.getDictItemId()).isEqualTo(11L);
        assertThat(result.getDictTypeId()).isEqualTo(42L);
        assertThat(result.getTypeCode()).isNull();
        assertThat(result).usingRecursiveComparison().ignoringFields("dictItemId", "typeCode").isEqualTo(source);
    }

    @Test
    void jobLogViewMapsEveryExposedField() {
        SystemJobLog source = SystemJobLog.builder()
                .id(19L).jobId(20L).jobName("日志清理").jobGroup("system").handlerName("jobLogClean")
                .jobParams("{}").status(1).triggerType(0).startTime(CREATED).endTime(UPDATED)
                .durationMs(3600000L).errorMessage("执行失败").createTime(CREATED)
                .creator(7L).updater(8L).updateTime(UPDATED).build();
        SystemJobLogVO expected = SystemJobLogVO.builder()
                .id(19L).jobId(20L).jobName("日志清理").jobGroup("system").handlerName("jobLogClean")
                .jobParams("{}").status(1).triggerType(0).startTime(CREATED).endTime(UPDATED)
                .durationMs(3600000L).errorMessage("执行失败").createTime(CREATED).build();

        assertThat(SystemJobLogAssembler.INSTANCE.toVO(source)).isEqualTo(expected);
        SystemJobLog second = SystemJobLog.builder().id(21L).jobId(22L).build();
        var result = SystemJobLogAssembler.INSTANCE.toVOList(List.of(source, second));
        assertThat(result).containsExactly(expected, SystemJobLogVO.builder().id(21L).jobId(22L).build());
        result.getFirst().setJobName("仅修改视图");
        assertThat(source.getJobName()).isEqualTo("日志清理");
    }

    @Test
    void nullSourcesReturnNullForEverySingleObjectMapping() {
        assertThat(SystemDictTypeAssembler.INSTANCE.toEntity((AddSystemDictTypeDTO) null)).isNull();
        assertThat(SystemDictTypeAssembler.INSTANCE.toEntity((UpdateSystemDictTypeDTO) null)).isNull();
        assertThat(SystemDictTypeAssembler.INSTANCE.toQueryVO(null)).isNull();
        assertThat(SystemDictTypeAssembler.INSTANCE.toFindVO(null)).isNull();
        assertThat(SystemDictTypeAssembler.INSTANCE.toSimpleVO(null)).isNull();
        assertThat(SystemDictTypeAssembler.INSTANCE.toExportVO(null)).isNull();
        assertThat(SystemDictItemAssembler.INSTANCE.toEntity((AddSystemDictItemDTO) null)).isNull();
        assertThat(SystemDictItemAssembler.INSTANCE.toEntity((UpdateSystemDictItemDTO) null)).isNull();
        assertThat(SystemDictItemAssembler.INSTANCE.toQueryVO(null)).isNull();
        assertThat(SystemJobLogAssembler.INSTANCE.toVO(null)).isNull();
    }

    @Test
    void nullAndEmptyJobLogListsReturnIndependentMutableEmptyLists() {
        var nullResult = SystemJobLogAssembler.INSTANCE.toVOList(null);
        var emptyResult = SystemJobLogAssembler.INSTANCE.toVOList(List.of());
        assertThat(nullResult).isEmpty();
        assertThat(emptyResult).isEmpty();
        nullResult.add(new SystemJobLogVO());
        emptyResult.add(new SystemJobLogVO());
        assertThat(nullResult).hasSize(1);
        assertThat(emptyResult).hasSize(1);
        assertThat(SystemJobLogAssembler.INSTANCE.toVOList(null)).isEmpty();
        assertThat(SystemJobLogAssembler.INSTANCE.toVOList(List.of())).isEmpty();
    }

    @Test
    void ossDtosMapOnlyEditableFieldsAndLeaveServerStateUntouched() {
        AddSystemOssConfigDTO add = AddSystemOssConfigDTO.builder()
                .name("主 MinIO").storageType("S3_COMPATIBLE").endpoint("https://oss.example.com")
                .region("us-east-1").accessKeyId("access").accessKeySecret("secret")
                .bucketName("panda").pathPrefix("panda-admin").publicBaseUrl("https://cdn.example.com")
                .pathStyleAccessEnabled(true).localRootPath("ignored-for-s3").priority(3)
                .status(0).remark("主存储").build();
        UpdateSystemOssConfigDTO update = UpdateSystemOssConfigDTO.builder()
                .name(add.getName()).storageType(add.getStorageType()).endpoint(add.getEndpoint())
                .region(add.getRegion()).accessKeyId(add.getAccessKeyId())
                .accessKeySecret(add.getAccessKeySecret()).bucketName(add.getBucketName())
                .pathPrefix(add.getPathPrefix()).publicBaseUrl(add.getPublicBaseUrl())
                .pathStyleAccessEnabled(add.getPathStyleAccessEnabled())
                .localRootPath(add.getLocalRootPath()).priority(add.getPriority())
                .status(add.getStatus()).remark(add.getRemark()).build();

        SystemOssConfig expected = SystemOssConfig.builder()
                .name("主 MinIO").storageType("S3_COMPATIBLE").endpoint("https://oss.example.com")
                .region("us-east-1").accessKeyId("access").accessKeySecret("secret")
                .bucketName("panda").pathPrefix("panda-admin").publicBaseUrl("https://cdn.example.com")
                .pathStyleAccessEnabled(true).localRootPath("ignored-for-s3").priority(3)
                .status(0).remark("主存储").build();

        assertThat(SystemOssConfigAssembler.INSTANCE.toEntity(add)).isEqualTo(expected);
        assertThat(SystemOssConfigAssembler.INSTANCE.toEntity(update)).isEqualTo(expected);
        assertThat(expected.getId()).isNull();
        assertThat(expected.getCreator()).isNull();
        assertThat(expected.getCreateTime()).isNull();
        assertThat(expected.getUpdater()).isNull();
        assertThat(expected.getUpdateTime()).isNull();
        assertThat(expected.getActive()).isNull();
        assertThat(expected.getHealthStatus()).isNull();
        assertThat(expected.getLastCheckTime()).isNull();
        assertThat(expected.getLastSuccessTime()).isNull();
        assertThat(expected.getLastFailureTime()).isNull();
        assertThat(expected.getFailureCount()).isNull();
        assertThat(expected.getLastErrorMessage()).isNull();
    }

    @Test
    void ossViewsMapResponseFieldsAndLeaveComputedFlagsToTheService() {
        SystemOssConfig source = SystemOssConfig.builder()
                .id(31L).creator(7L).createTime(CREATED).updater(8L).updateTime(UPDATED)
                .name("主 MinIO").storageType("S3_COMPATIBLE").endpoint("https://oss.example.com")
                .region("us-east-1").accessKeyId("access").accessKeySecret("secret")
                .bucketName("panda").pathPrefix("panda-admin").publicBaseUrl("https://cdn.example.com")
                .pathStyleAccessEnabled(false).localRootPath(null).priority(3).status(0).active(true)
                .healthStatus(1).lastCheckTime(CREATED).lastSuccessTime(CREATED)
                .lastFailureTime(UPDATED).failureCount(0).lastErrorMessage("连接超时").remark("主存储").build();

        QuerySystemOssConfigVO query = SystemOssConfigAssembler.INSTANCE.toQueryVO(source);
        assertThat(query.getSecretConfigured()).isNull();
        assertThat(query.getLocalRootConfigured()).isNull();
        assertThat(query).usingRecursiveComparison()
                .ignoringFields("secretConfigured", "localRootConfigured")
                .isEqualTo(source);

        FindSystemOssConfigVO detail = SystemOssConfigAssembler.INSTANCE.toFindVO(source);
        assertThat(detail.getSecretConfigured()).isNull();
        assertThat(detail.getLocalRootConfigured()).isNull();
        assertThat(detail).usingRecursiveComparison()
                .ignoringFields("secretConfigured", "localRootConfigured")
                .isEqualTo(source);
    }

    @Test
    void jobDtosMapBusinessFieldsWithoutLeakingServerRunState() {
        AddSystemJobDTO add = AddSystemJobDTO.builder()
                .jobName("日志清理").jobGroup("system").handlerName("jobLogClean")
                .jobParams("{\"days\":7}").cronExpression("0 0 3 * * *").misfirePolicy(3)
                .concurrent(0).status(0).remark("每天清理").build();
        UpdateSystemJobDTO update = UpdateSystemJobDTO.builder()
                .jobName(add.getJobName()).jobGroup(add.getJobGroup()).handlerName(add.getHandlerName())
                .jobParams(add.getJobParams()).cronExpression(add.getCronExpression())
                .misfirePolicy(add.getMisfirePolicy()).concurrent(add.getConcurrent())
                .status(add.getStatus()).remark(add.getRemark()).build();

        SystemJob expected = SystemJob.builder()
                .jobName("日志清理").jobGroup("system").handlerName("jobLogClean")
                .jobParams("{\"days\":7}").cronExpression("0 0 3 * * *").misfirePolicy(3)
                .concurrent(0).status(0).remark("每天清理").build();

        assertThat(SystemJobAssembler.INSTANCE.toEntity(add)).isEqualTo(expected);
        assertThat(SystemJobAssembler.INSTANCE.toEntity(update)).isEqualTo(expected);
        assertThat(expected.getId()).isNull();
        assertThat(expected.getCreator()).isNull();
        assertThat(expected.getCreateTime()).isNull();
        assertThat(expected.getUpdater()).isNull();
        assertThat(expected.getUpdateTime()).isNull();
        assertThat(expected.getLastRunTime()).isNull();
        assertThat(expected.getNextRunTime()).isNull();
    }

    @Test
    void jobViewMapsPersistedFieldsAndLeavesHandlerMetadataToTheService() {
        SystemJob source = SystemJob.builder()
                .id(19L).creator(7L).createTime(CREATED).updater(8L).updateTime(UPDATED)
                .jobName("日志清理").jobGroup("system").handlerName("jobLogClean")
                .jobParams("{}").cronExpression("0 0 3 * * *").misfirePolicy(3).concurrent(0)
                .status(0).lastRunTime(CREATED).nextRunTime(UPDATED).remark("每天清理").build();
        SystemJobVO expected = SystemJobVO.builder()
                .id(19L).jobName("日志清理").jobGroup("system").handlerName("jobLogClean")
                .jobParams("{}").cronExpression("0 0 3 * * *").misfirePolicy(3).concurrent(0)
                .status(0).lastRunTime(CREATED).nextRunTime(UPDATED).remark("每天清理")
                .createTime(CREATED).updateTime(UPDATED).build();

        assertThat(SystemJobAssembler.INSTANCE.toVO(source)).isEqualTo(expected);
        assertThat(expected.getHandlerGroup()).isNull();
        assertThat(expected.getHandlerClassName()).isNull();
        assertThat(expected.getHandlerDescription()).isNull();
    }

    @Test
    void nullOssAndJobSourcesReturnNullWithoutInventingDefaults() {
        assertThat(SystemOssConfigAssembler.INSTANCE.toEntity((AddSystemOssConfigDTO) null)).isNull();
        assertThat(SystemOssConfigAssembler.INSTANCE.toEntity((UpdateSystemOssConfigDTO) null)).isNull();
        assertThat(SystemOssConfigAssembler.INSTANCE.toQueryVO(null)).isNull();
        assertThat(SystemOssConfigAssembler.INSTANCE.toFindVO(null)).isNull();
        assertThat(SystemJobAssembler.INSTANCE.toEntity((AddSystemJobDTO) null)).isNull();
        assertThat(SystemJobAssembler.INSTANCE.toEntity((UpdateSystemJobDTO) null)).isNull();
        assertThat(SystemJobAssembler.INSTANCE.toVO(null)).isNull();
    }

    @Test
    void nullAndEmptyOssAndJobListsReturnIndependentMutableEmptyLists() {
        var nullOss = SystemOssConfigAssembler.INSTANCE.toQueryVOList(null);
        var emptyOss = SystemOssConfigAssembler.INSTANCE.toQueryVOList(List.of());
        assertThat(nullOss).isEmpty();
        assertThat(emptyOss).isEmpty();
        nullOss.add(new QuerySystemOssConfigVO());
        emptyOss.add(new QuerySystemOssConfigVO());
        assertThat(nullOss).hasSize(1);
        assertThat(emptyOss).hasSize(1);

        var nullJobs = SystemJobAssembler.INSTANCE.toVOList(null);
        var emptyJobs = SystemJobAssembler.INSTANCE.toVOList(List.of());
        assertThat(nullJobs).isEmpty();
        assertThat(emptyJobs).isEmpty();
        nullJobs.add(new SystemJobVO());
        emptyJobs.add(new SystemJobVO());
        assertThat(nullJobs).hasSize(1);
        assertThat(emptyJobs).hasSize(1);
    }
}
