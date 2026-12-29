package com.panda.dal.convert;

import com.panda.system.domain.convert.SystemUsersConvert;
import com.panda.system.domain.convert.SystemRoleConvert;
import com.panda.system.domain.convert.SystemNotificationConvert;
import com.panda.system.domain.convert.SystemMenuConvert;
import com.panda.system.domain.convert.SystemConfigConvert;
import com.panda.system.domain.dto.config.AddSystemConfigDTO;
import com.panda.system.domain.dto.config.UpdateSystemConfigDTO;
import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.entity.SystemConfig;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.config.FindSystemConfigVO;
import com.panda.system.domain.vo.config.QuerySystemConfigVO;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;
import com.panda.system.domain.vo.notification.FindSystemNotificationVO;
import com.panda.system.domain.vo.notification.QuerySystemNotificationVO;
import com.panda.system.domain.vo.user.SimpleSystemUserVO;
import com.panda.system.domain.vo.user.UserImportTemplateVO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SystemServiceMappingTest {

    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 20, 9, 30);
    private static final LocalDateTime UPDATED = CREATED.plusHours(1);

    @Test
    void userCreationMapsEditableProfileFieldsAndLeavesCredentialsAndServerStateToTheService() {
        AddSystemUserDTO dto = AddSystemUserDTO.builder()
                .username("panda01")
                .realName("熊猫管理员")
                .remark("内部账号")
                .email("panda@example.com")
                .mobile("13800138000")
                .sex(1)
                .avatar("https://cdn.example.com/avatar.png")
                .password("plain-text-must-not-leak")
                .build();

        SystemUsers entity = SystemUsersConvert.INSTANCE.toEntity(dto);

        assertThat(entity.getUsername()).isEqualTo("panda01");
        assertThat(entity.getRealName()).isEqualTo("熊猫管理员");
        assertThat(entity.getRemark()).isEqualTo("内部账号");
        assertThat(entity.getEmail()).isEqualTo("panda@example.com");
        assertThat(entity.getMobile()).isEqualTo("13800138000");
        assertThat(entity.getSex()).isEqualTo(1);
        assertThat(entity.getAvatar()).isEqualTo("https://cdn.example.com/avatar.png");
        assertThat(entity.getPassword()).isNull();
        assertThat(entity.getStatus()).isNull();
        assertThat(entity.getContactAddress()).isNull();
        assertThat(entity.getIntroduction()).isNull();
        assertThat(entity.getId()).isNull();
        assertThat(entity.getCreator()).isNull();
        assertThat(entity.getCreateTime()).isNull();
        assertThat(entity.getUpdater()).isNull();
        assertThat(entity.getUpdateTime()).isNull();
        assertThat(entity.getAuthVersion()).isNull();
        assertThat(entity.getLoginIp()).isNull();
        assertThat(entity.getLoginTime()).isNull();
    }

    @Test
    void userUpdateMapsTheIdentifierAndSelfServiceFieldsWithoutReplacingSensitiveState() {
        UpdateSystemUserDTO dto = UpdateSystemUserDTO.builder()
                .id(42L)
                .username("panda02")
                .realName("熊猫运营")
                .mobile("13900139000")
                .email("ops@example.com")
                .contactAddress("研发中心")
                .introduction("负责平台运营")
                .build();

        SystemUsers entity = SystemUsersConvert.INSTANCE.toEntity(dto);

        assertThat(entity.getId()).isEqualTo(42L);
        assertThat(entity.getUsername()).isEqualTo("panda02");
        assertThat(entity.getRealName()).isEqualTo("熊猫运营");
        assertThat(entity.getContactAddress()).isEqualTo("研发中心");
        assertThat(entity.getIntroduction()).isEqualTo("负责平台运营");
        assertThat(entity.getPassword()).isNull();
        assertThat(entity.getStatus()).isNull();
        assertThat(entity.getAuthVersion()).isNull();
        assertThat(entity.getLoginIp()).isNull();
        assertThat(entity.getLoginTime()).isNull();
    }

    @Test
    void importedUserRowsMapOnlyIdentityFieldsAndStillRequireValidationDefaults() {
        UserImportTemplateVO source = UserImportTemplateVO.builder()
                .username("imported01")
                .realName("导入用户")
                .email("imported@example.com")
                .mobile("13700137000")
                .sex(0)
                .build();

        AddSystemUserDTO dto = SystemUsersConvert.INSTANCE.toAddDTO(source);

        assertThat(dto.getUsername()).isEqualTo("imported01");
        assertThat(dto.getRealName()).isEqualTo("导入用户");
        assertThat(dto.getEmail()).isEqualTo("imported@example.com");
        assertThat(dto.getMobile()).isEqualTo("13700137000");
        assertThat(dto.getSex()).isZero();
        assertThat(dto.getPassword()).isNull();
        assertThat(dto.getAvatar()).isNull();
        assertThat(dto.getRemark()).isNull();
    }

    @Test
    void simpleUserListMappingProducesIndependentViews() {
        SystemUsers entity = SystemUsers.builder()
                .id(7L)
                .username("viewer")
                .realName("只读用户")
                .build();

        List<SimpleSystemUserVO> views = SystemUsersConvert.INSTANCE.toSimpleVOList(List.of(entity));

        assertThat(views).containsExactly(SimpleSystemUserVO.builder()
                .id(7L)
                .username("viewer")
                .realName("只读用户")
                .build());
        views.getFirst().setRealName("视图名称");
        assertThat(entity.getRealName()).isEqualTo("只读用户");
    }

    @Test
    void roleCreationMapsEditableStateWhileUpdatesCannotChangeTheRoleType() {
        AddSystemRoleDTO add = AddSystemRoleDTO.builder()
                .name("审计员")
                .code("AUDITOR")
                .sort(4)
                .status(0)
                .type(3)
                .remark("只读审计角色")
                .build();
        UpdateSystemRoleDTO update = UpdateSystemRoleDTO.builder()
                .id(11L)
                .name("审计主管")
                .code("AUDIT_LEAD")
                .sort(2)
                .status(1)
                .remark("更新后的角色")
                .build();

        SystemRole created = SystemRoleConvert.INSTANCE.toEntity(add);
        SystemRole updated = SystemRoleConvert.INSTANCE.toEntity(update);

        assertThat(created.getName()).isEqualTo("审计员");
        assertThat(created.getCode()).isEqualTo("AUDITOR");
        assertThat(created.getSort()).isEqualTo(4);
        assertThat(created.getStatus()).isZero();
        assertThat(created.getType()).isEqualTo(3);
        assertThat(created.getRemark()).isEqualTo("只读审计角色");
        assertThat(created.getId()).isNull();
        assertThat(created.getCreator()).isNull();
        assertThat(created.getCreateTime()).isNull();
        assertThat(created.getUpdater()).isNull();
        assertThat(created.getUpdateTime()).isNull();

        assertThat(updated.getId()).isEqualTo(11L);
        assertThat(updated.getName()).isEqualTo("审计主管");
        assertThat(updated.getCode()).isEqualTo("AUDIT_LEAD");
        assertThat(updated.getSort()).isEqualTo(2);
        assertThat(updated.getStatus()).isEqualTo(1);
        assertThat(updated.getRemark()).isEqualTo("更新后的角色");
        assertThat(updated.getType()).isNull();
        assertThat(updated.getCreator()).isNull();
        assertThat(updated.getCreateTime()).isNull();
        assertThat(updated.getUpdater()).isNull();
        assertThat(updated.getUpdateTime()).isNull();
    }

    @Test
    void menuMappingsPreserveRouteFieldsAndLeaveAuditAndTreeRelationsToTheirOwners() {
        AddSystemMenuDTO add = AddSystemMenuDTO.builder()
                .name("通知中心")
                .titleZhCn("通知中心")
                .titleEn("Notifications")
                .type(1)
                .sort(9)
                .parentId(100L)
                .path("notification")
                .component("system/notification/index")
                .componentName("SystemNotification")
                .status(0)
                .redirect("/system/notification")
                .activePath("/system/notification")
                .link("https://example.com")
                .iframeSrc("https://example.com/embed")
                .affix(true)
                .badge("new")
                .badgeType("dot")
                .hideBreadcrumb(true)
                .visible(false)
                .keepAlive(true)
                .alwaysShow(false)
                .build();

        SystemMenu created = SystemMenuConvert.INSTANCE.toEntity(add);

        assertThat(created.getName()).isEqualTo("通知中心");
        assertThat(created.getTitleZhCn()).isEqualTo("通知中心");
        assertThat(created.getTitleEn()).isEqualTo("Notifications");
        assertThat(created.getType()).isEqualTo(1);
        assertThat(created.getParentId()).isEqualTo(100L);
        assertThat(created.getPath()).isEqualTo("notification");
        assertThat(created.getComponent()).isEqualTo("system/notification/index");
        assertThat(created.getComponentName()).isEqualTo("SystemNotification");
        assertThat(created.getRedirect()).isEqualTo("/system/notification");
        assertThat(created.getActivePath()).isEqualTo("/system/notification");
        assertThat(created.getLink()).isEqualTo("https://example.com");
        assertThat(created.getIframeSrc()).isEqualTo("https://example.com/embed");
        assertThat(created.getAffix()).isTrue();
        assertThat(created.getBadge()).isEqualTo("new");
        assertThat(created.getBadgeType()).isEqualTo("dot");
        assertThat(created.getHideBreadcrumb()).isTrue();
        assertThat(created.getVisible()).isFalse();
        assertThat(created.getKeepAlive()).isTrue();
        assertThat(created.getAlwaysShow()).isFalse();
        assertThat(created.getId()).isNull();
        assertThat(created.getCreateTime()).isNull();

        SystemMenu stored = SystemMenu.builder()
                .id(9L)
                .creator(3L)
                .createTime(CREATED)
                .updater(4L)
                .updateTime(UPDATED)
                .name("菜单")
                .type(0)
                .sort(1)
                .parentId(0L)
                .path("/system")
                .component("LAYOUT")
                .componentName("SystemLayout")
                .status(0)
                .visible(true)
                .keepAlive(true)
                .build();

        QuerySystemMenuVO query = SystemMenuConvert.INSTANCE.toQueryVOList(List.of(stored)).getFirst();
        FindSystemMenuVO detail = SystemMenuConvert.INSTANCE.toFindVO(stored);
        GetSystemMenuTreeVO tree = SystemMenuConvert.INSTANCE.toTreeVO(stored);

        assertThat(query.getId()).isEqualTo(9L);
        assertThat(query.getCreator()).isEqualTo(3L);
        assertThat(query.getCreateTime()).isEqualTo(CREATED);
        assertThat(query.getUpdateTime()).isEqualTo(UPDATED);
        assertThat(query.getPath()).isEqualTo("/system");
        assertThat(detail.getId()).isEqualTo(9L);
        assertThat(detail.getComponentName()).isEqualTo("SystemLayout");
        assertThat(tree.getId()).isEqualTo(9L);
        assertThat(tree.getComponent()).isEqualTo("LAYOUT");
        assertThat(tree.getChildren()).isNull();
    }

    @Test
    void configMappingsKeepKeysAndAuditFieldsUnderServiceControl() {
        AddSystemConfigDTO add = new AddSystemConfigDTO("display", "display.title", "Panda", "系统标题");
        UpdateSystemConfigDTO update = new UpdateSystemConfigDTO("security", "panda", "登录安全配置");

        SystemConfig created = SystemConfigConvert.INSTANCE.toEntity(add);
        SystemConfig updated = SystemConfigConvert.INSTANCE.toEntity(update);

        assertThat(created.getConfigGroup()).isEqualTo("display");
        assertThat(created.getConfigKey()).isEqualTo("display.title");
        assertThat(created.getConfigValue()).isEqualTo("Panda");
        assertThat(created.getDescription()).isEqualTo("系统标题");
        assertThat(created.getId()).isNull();
        assertThat(created.getCreateTime()).isNull();

        assertThat(updated.getConfigGroup()).isEqualTo("security");
        assertThat(updated.getConfigKey()).isNull();
        assertThat(updated.getConfigValue()).isEqualTo("panda");
        assertThat(updated.getDescription()).isEqualTo("登录安全配置");
        assertThat(updated.getId()).isNull();
        assertThat(updated.getCreator()).isNull();
        assertThat(updated.getUpdater()).isNull();

        SystemConfig stored = SystemConfig.builder()
                .id(88L)
                .creator(5L)
                .createTime(CREATED)
                .updater(6L)
                .updateTime(UPDATED)
                .configGroup("display")
                .configKey("display.title")
                .configValue("Panda")
                .description("系统标题")
                .build();
        QuerySystemConfigVO query = SystemConfigConvert.INSTANCE.toQueryVO(stored);
        FindSystemConfigVO detail = SystemConfigConvert.INSTANCE.toFindVO(stored);

        assertThat(query.getId()).isEqualTo(88L);
        assertThat(query.getCreator()).isEqualTo(5L);
        assertThat(query.getCreateTime()).isEqualTo(CREATED);
        assertThat(query.getConfigId()).isNull();
        assertThat(query.getConfigKey()).isEqualTo("display.title");
        assertThat(detail.getId()).isEqualTo(88L);
        assertThat(detail.getConfigId()).isNull();
        assertThat(detail.getConfigValue()).isEqualTo("Panda");
    }

    @Test
    void notificationMappingsCopyPersistedFieldsAndLeaveRuleSerializationToTheService() {
        AddSystemNotificationDTO add = AddSystemNotificationDTO.builder()
                .title("系统维护")
                .category("system")
                .summary("维护公告")
                .content("今晚进行系统维护")
                .priority("IMPORTANT")
                .targetType("ALL")
                .link("/system/notification")
                .status(1)
                .build();
        UpdateSystemNotificationDTO update = new UpdateSystemNotificationDTO();
        update.setTitle("维护完成");
        update.setCategory("system");
        update.setSummary("完成公告");
        update.setContent("系统维护已完成");
        update.setPriority("NORMAL");
        update.setTargetType("ROLE");
        update.setLink("/system/notification");
        update.setStatus(1);

        SystemNotification created = SystemNotificationConvert.INSTANCE.toEntity(add);
        SystemNotification updated = SystemNotificationConvert.INSTANCE.toEntity(update);

        assertThat(created.getTitle()).isEqualTo("系统维护");
        assertThat(created.getCategory()).isEqualTo("system");
        assertThat(created.getSummary()).isEqualTo("维护公告");
        assertThat(created.getContent()).isEqualTo("今晚进行系统维护");
        assertThat(created.getPriority()).isEqualTo("IMPORTANT");
        assertThat(created.getLink()).isEqualTo("/system/notification");
        assertThat(created.getTargetType()).isNull();
        assertThat(created.getTargetIds()).isNull();
        assertThat(created.getTargetRules()).isNull();
        assertThat(created.getDeliverChannels()).isNull();
        assertThat(created.getRemindChannels()).isNull();
        assertThat(created.getAttachments()).isNull();
        assertThat(created.getPublishTime()).isNull();
        assertThat(created.getPublishEndTime()).isNull();
        assertThat(created.getStatus()).isNull();
        assertThat(created.getId()).isNull();
        assertThat(created.getCreator()).isNull();

        assertThat(updated.getTitle()).isEqualTo("维护完成");
        assertThat(updated.getContent()).isEqualTo("系统维护已完成");
        assertThat(updated.getTargetType()).isNull();
        assertThat(updated.getTargetRules()).isNull();
        assertThat(updated.getDeliverChannels()).isNull();
        assertThat(updated.getAttachments()).isNull();
        assertThat(updated.getStatus()).isNull();
        assertThat(updated.getId()).isNull();

        SystemNotification stored = SystemNotification.builder()
                .id(15L)
                .creator(1L)
                .createTime(CREATED)
                .updater(2L)
                .updateTime(UPDATED)
                .title("维护公告")
                .category("system")
                .summary("摘要")
                .content("正文")
                .priority("URGENT")
                .targetType("RULES")
                .targetRules("[{\"mode\":\"INCLUDE\",\"targetType\":\"USER\",\"ids\":[7]}]")
                .deliverChannels("BOARD,POPUP")
                .remindChannels("INAPP")
                .attachments("[{\"name\":\"说明.pdf\",\"url\":\"/download\"}]")
                .status(1)
                .publishTime(CREATED)
                .publishEndTime(UPDATED)
                .build();
        QuerySystemNotificationVO query = SystemNotificationConvert.INSTANCE.toQueryVO(stored);
        FindSystemNotificationVO detail = SystemNotificationConvert.INSTANCE.toFindVO(stored);

        assertThat(query.getId()).isEqualTo(15L);
        assertThat(query.getCreator()).isEqualTo(1L);
        assertThat(query.getCreateTime()).isEqualTo(CREATED);
        assertThat(query.getUpdateTime()).isEqualTo(UPDATED);
        assertThat(query.getTargetType()).isEqualTo("RULES");
        assertThat(query.getTargetIds()).isNull();
        assertThat(query.getTargetRules()).isNull();
        assertThat(query.getDeliverChannels()).isNull();
        assertThat(query.getAttachments()).isNull();
        assertThat(detail.getId()).isEqualTo(15L);
        assertThat(detail.getRemindChannels()).isEqualTo("INAPP");
        assertThat(detail.getTargetIds()).isNull();
        assertThat(detail.getTargetRules()).isNull();
        assertThat(detail.getDeliverChannels()).isNull();
        assertThat(detail.getAttachments()).isNull();
    }
}
