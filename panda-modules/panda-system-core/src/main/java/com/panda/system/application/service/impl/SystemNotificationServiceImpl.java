package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageResult;
import com.panda.common.enums.NotificationChannel;
import com.panda.common.enums.NotificationPriority;
import com.panda.common.enums.NotificationTargetType;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ThrowUtil;
import com.panda.common.util.UrlValidationUtils;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.system.domain.dto.notification.NotificationAttachmentDTO;
import com.panda.system.domain.dto.notification.NotificationTargetRuleDTO;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.convert.SystemNotificationConvert;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.entity.SystemNotificationTarget;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.notification.FindSystemNotificationVO;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.domain.vo.notification.NotificationReceiptStatsVO;
import com.panda.system.domain.vo.notification.QuerySystemNotificationVO;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationMapper;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationTargetMapper;
import com.panda.system.application.service.SystemNotificationService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUsersService;
import com.panda.system.application.service.notification.NotificationReminderSender;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.panda.system.domain.entity.table.SystemNotificationTableDef.SYSTEM_NOTIFICATION;
import static com.panda.system.domain.entity.table.SystemNotificationTargetTableDef.SYSTEM_NOTIFICATION_TARGET;
import static com.mybatisflex.core.query.QueryMethods.bracket;
import static com.mybatisflex.core.query.QueryMethods.exists;

/**
 * 系统通知 ServiceImpl
 *
 * @author panda
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemNotificationServiceImpl
        extends ServiceImpl<SystemNotificationMapper, SystemNotification>
        implements SystemNotificationService {

    /** 通知列表允许高级查询的字段白名单 */
    private static final Map<String, FieldSpec> NOTIFICATION_ADVANCED_FIELDS = Map.of(
            "title", new FieldSpec(SYSTEM_NOTIFICATION.TITLE, FieldType.TEXT),
            "category", new FieldSpec(SYSTEM_NOTIFICATION.CATEGORY, FieldType.TEXT),
            "priority", new FieldSpec(SYSTEM_NOTIFICATION.PRIORITY, FieldType.TEXT),
            "targetType", new FieldSpec(SYSTEM_NOTIFICATION.TARGET_TYPE, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_NOTIFICATION.STATUS, FieldType.NUMBER),
            "readRequired", new FieldSpec(SYSTEM_NOTIFICATION.READ_REQUIRED, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_NOTIFICATION.CREATE_TIME, FieldType.DATETIME),
            "publishTime", new FieldSpec(SYSTEM_NOTIFICATION.PUBLISH_TIME, FieldType.DATETIME)
    );

    /** 草稿 */
    private static final Integer STATUS_DRAFT = 0;
    /** 已发布 */
    private static final Integer STATUS_PUBLISHED = 1;
    /** 已撤回 */
    private static final Integer STATUS_OFFLINE = 2;
    /** 未发布（定时等待，到达开始时间后自动发布） */
    private static final Integer STATUS_SCHEDULED = 3;
    /** 已过期（系统自动计算） */
    private static final Integer STATUS_EXPIRED = 4;
    /** 规则方式：包含 */
    private static final String MODE_INCLUDE = "INCLUDE";
    /** 规则方式：排除 */
    private static final String MODE_EXCLUDE = "EXCLUDE";
    /** 默认发布提醒渠道：站内信 */
    private static final String REMIND_CHANNEL_DEFAULT = "INAPP";
    /** 登录弹窗单次最多展示条数（与接口层 @Max 保持一致） */
    private static final int MAX_POPUP_LIMIT = 20;
    /** 置顶区单次最多展示条数（与接口层 @Max 保持一致） */
    private static final int MAX_PINNED_LIMIT = 20;
    /** 顶部横幅单次最多展示条数（与接口层 @Max 保持一致） */
    private static final int MAX_BANNER_LIMIT = 10;

    private final SystemNotificationMapper systemNotificationMapper;
    private final SystemNotificationTargetMapper systemNotificationTargetMapper;
    private final SystemRoleService systemRoleService;
    private final SystemUsersService systemUsersService;
    /**
     * 发布提醒投递器：可选渠道以容器中真实存在的实现为准，
     * 避免出现「后台能勾选、发布后却没人发送」的空配置。
     */
    private final List<NotificationReminderSender> reminderSenders;

    // ==================== Admin CRUD ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createNotification(AddSystemNotificationDTO dto) {
        String link = normalizeNotificationLink(dto.getLink());
        validatePriority(dto.getPriority());
        List<NotificationTargetRuleDTO> rules = resolveTargetRules(dto.getTargetType(), dto.getTargetIds(), dto.getTargetRules());
        Integer status = resolveCreateStatus(dto.getStatus());
        LocalDateTime publishTime = resolvePublishStartTime(status, dto.getPublishTime());
        LocalDateTime publishEndTime = resolvePublishEndTime(publishTime, dto.getPublishEndTime());
        String deliverChannels = resolveDeliverChannels(dto.getDeliverChannels());
        Integer readRequired = normalizeRange(dto.getReadRequired(), 2, "阅读要求");
        String remindChannels = normalizeRemindChannels(dto.getRemindChannels());
        List<NotificationAttachmentDTO> attachments = normalizeAttachments(dto.getAttachments());

        SystemNotification entity = SystemNotificationConvert.INSTANCE.toEntity(dto);
        applyTargetRules(entity, rules);
        entity.setLink(link);
        entity.setStatus(status);
        entity.setPublishTime(publishTime);
        entity.setPublishEndTime(publishEndTime);
        entity.setDeliverChannels(deliverChannels);
        entity.setReadRequired(readRequired);
        entity.setRemindChannels(remindChannels);
        entity.setAttachments(serializeAttachments(attachments));
        entity.setSummary(resolveSummary(dto.getSummary(), dto.getContent()));
        boolean saved = save(entity);
        if (!saved) {
            return false;
        }
        replaceTargets(entity.getId(), rules);
        if (ObjUtil.equal(status, STATUS_PUBLISHED)) {
            afterCommit(() -> dispatchReminders(entity));
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateNotification(Long id, UpdateSystemNotificationDTO dto) {
        SystemNotification existing = getRequiredNotification(id);
        String link = normalizeNotificationLink(dto.getLink());
        validatePriority(dto.getPriority());
        List<NotificationTargetRuleDTO> rules = resolveTargetRules(dto.getTargetType(), dto.getTargetIds(), dto.getTargetRules());
        Integer status = dto.getStatus();
        LocalDateTime publishTime = resolvePublishStartTime(status, dto.getPublishTime());
        LocalDateTime publishEndTime = resolvePublishEndTime(publishTime, dto.getPublishEndTime());
        String deliverChannels = resolveDeliverChannels(dto.getDeliverChannels());
        Integer readRequired = normalizeRange(dto.getReadRequired(), 2, "阅读要求");
        String remindChannels = normalizeRemindChannels(dto.getRemindChannels());
        List<NotificationAttachmentDTO> attachments = normalizeAttachments(dto.getAttachments());

        boolean wasPublished = ObjUtil.equal(existing.getStatus(), STATUS_PUBLISHED);
        SystemNotification entity = SystemNotificationConvert.INSTANCE.toEntity(dto);
        entity.setId(id);
        applyTargetRules(entity, rules);
        entity.setStatus(status);
        entity.setLink(link);
        entity.setPublishTime(publishTime);
        entity.setPublishEndTime(publishEndTime);
        entity.setDeliverChannels(deliverChannels);
        entity.setReadRequired(readRequired);
        entity.setRemindChannels(remindChannels);
        entity.setAttachments(serializeAttachments(attachments));
        entity.setSummary(resolveSummary(dto.getSummary(), dto.getContent()));
        boolean updated = updateById(entity);
        if (updated) {
            replaceTargets(id, rules);
            if (!wasPublished && ObjUtil.equal(status, STATUS_PUBLISHED)) {
                entity.setCreateTime(existing.getCreateTime());
                afterCommit(() -> dispatchReminders(entity));
            }
        }
        return updated;
    }

    @Override
    public Boolean updateNotificationStatus(Long id, Integer status) {
        SystemNotification existing = getRequiredNotification(id);
        ThrowUtil.throwIf(
                ObjUtil.notEqual(status, STATUS_PUBLISHED) && ObjUtil.notEqual(status, STATUS_OFFLINE),
                "快捷操作仅支持发布或撤回！"
        );

        boolean wasPublished = ObjUtil.equal(existing.getStatus(), STATUS_PUBLISHED);
        SystemNotification entity = new SystemNotification();
        entity.setId(id);
        entity.setStatus(status);
        boolean updated = updateById(entity);
        if (updated && !wasPublished && ObjUtil.equal(status, STATUS_PUBLISHED)) {
            existing.setStatus(STATUS_PUBLISHED);
            afterCommit(() -> dispatchReminders(existing));
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteNotification(Long id) {
        getRequiredNotification(id);
        systemNotificationTargetMapper.deleteByNotificationId(id);
        boolean removed = removeById(id);
        ThrowUtil.throwIf(!removed, "删除通知失败！");
        return true;
    }

    @Override
    public PageResult<QuerySystemNotificationVO> pageNotifications(QuerySystemNotificationDTO dto) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(SYSTEM_NOTIFICATION.TITLE.like(dto.getTitle()).when(StrUtil.isNotBlank(dto.getTitle())))
                .and(SYSTEM_NOTIFICATION.CATEGORY.eq(dto.getCategory()).when(StrUtil.isNotBlank(dto.getCategory())))
                .and(SYSTEM_NOTIFICATION.PRIORITY.eq(dto.getPriority()).when(StrUtil.isNotBlank(dto.getPriority())))
                .and(SYSTEM_NOTIFICATION.STATUS.eq(dto.getStatus()).when(ObjUtil.isNotEmpty(dto.getStatus())))
                .and(SYSTEM_NOTIFICATION.CREATE_TIME.ge(dto.getStartCreateTime()).when(ObjUtil.isNotEmpty(dto.getStartCreateTime())))
                .and(SYSTEM_NOTIFICATION.CREATE_TIME.le(dto.getEndCreateTime()).when(ObjUtil.isNotEmpty(dto.getEndCreateTime())))
                .orderBy(SYSTEM_NOTIFICATION.CREATE_TIME, false);
        if (StrUtil.isNotBlank(dto.getTargetType())) {
            queryWrapper.and(audienceScopeCondition(dto.getTargetType()));
        }
        AdvancedQueryBuilder.apply(queryWrapper, dto.getAdvancedQuery(), NOTIFICATION_ADVANCED_FIELDS);

        Page<SystemNotification> page = page(new Page<>(dto.getPageNo(), dto.getPageSize()), queryWrapper);
        Map<Long, List<Long>> targets = loadTargetIds(page.getRecords().stream().map(SystemNotification::getId).toList());
        List<QuerySystemNotificationVO> records = page.getRecords().stream()
                .map(entity -> toQueryVO(entity, targets.getOrDefault(entity.getId(), Collections.emptyList())))
                .toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public FindSystemNotificationVO getNotification(Long id) {
        SystemNotification entity = getRequiredNotification(id);
        return toFindVO(entity, systemNotificationTargetMapper.selectTargetIds(id));
    }

    @Override
    public NotificationReceiptStatsVO getReceiptStats(Long id) {
        SystemNotification notification = getRequiredNotification(id);
        boolean includeAll = ObjUtil.equal(notification.getTargetIncludeAll(), 1);
        boolean excludeAll = ObjUtil.equal(notification.getTargetExcludeAll(), 1);
        return NotificationReceiptStatsVO.builder()
                .notificationId(id)
                .readRequired(notification.getReadRequired())
                .audienceCount(systemNotificationMapper.countAudience(id, includeAll, excludeAll))
                .receiptCount(systemNotificationMapper.countReceipts(id))
                .build();
    }

    // ==================== 接收者侧能力 ====================

    @Override
    public List<NotificationItemVO> listMyPopups(Long userId, int limit) {
        return channelItems(userId, NotificationChannel.POPUP, Boolean.FALSE,
                Math.max(1, Math.min(limit, MAX_POPUP_LIMIT)));
    }

    @Override
    public List<NotificationItemVO> listMyPinned(Long userId, int limit) {
        return channelItems(userId, NotificationChannel.PINNED, null,
                Math.max(1, Math.min(limit, MAX_PINNED_LIMIT)));
    }

    @Override
    public List<NotificationItemVO> listMyBanners(Long userId, int limit) {
        return channelItems(userId, NotificationChannel.BANNER, null,
                Math.max(1, Math.min(limit, MAX_BANNER_LIMIT)));
    }

    /** 指定投递面的可见公告（已发布 + 受众命中），并把附件原始 JSON 解析为列表。 */
    private List<NotificationItemVO> channelItems(Long userId, NotificationChannel channel,
                                                  Boolean isRead, int limit) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        List<NotificationItemVO> items = systemNotificationMapper.selectChannelItems(userId, channel, isRead, limit);
        items.forEach(item -> item.setAttachmentList(parseAttachments(item.getAttachments())));
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int publishDueScheduledNotifications() {
        LocalDateTime now = LocalDateTime.now();
        int transitioned = 0;

        // 1) 定时公告：到达开始时间 → 已发布并推送；已过结束时间（错过窗口）→ 已过期
        List<SystemNotification> due = list(QueryWrapper.create()
                .where(SYSTEM_NOTIFICATION.STATUS.eq(STATUS_SCHEDULED))
                .and(SYSTEM_NOTIFICATION.PUBLISH_TIME.isNotNull())
                .and(SYSTEM_NOTIFICATION.PUBLISH_TIME.le(now))
                .orderBy(SYSTEM_NOTIFICATION.PUBLISH_TIME.asc(), SYSTEM_NOTIFICATION.ID.asc()));
        for (SystemNotification item : due) {
            boolean windowClosed = item.getPublishEndTime() != null && !item.getPublishEndTime().isAfter(now);
            SystemNotification update = new SystemNotification();
            update.setId(item.getId());
            update.setStatus(windowClosed ? STATUS_EXPIRED : STATUS_PUBLISHED);
            if (!updateById(update)) {
                continue;
            }
            transitioned++;
            if (!windowClosed) {
                item.setStatus(STATUS_PUBLISHED);
                afterCommit(() -> dispatchReminders(item));
            }
        }

        // 2) 已发布公告：到达结束时间 → 已过期（接收者不再可见）
        List<SystemNotification> expired = list(QueryWrapper.create()
                .where(SYSTEM_NOTIFICATION.STATUS.eq(STATUS_PUBLISHED))
                .and(SYSTEM_NOTIFICATION.PUBLISH_END_TIME.isNotNull())
                .and(SYSTEM_NOTIFICATION.PUBLISH_END_TIME.le(now)));
        for (SystemNotification item : expired) {
            SystemNotification update = new SystemNotification();
            update.setId(item.getId());
            update.setStatus(STATUS_EXPIRED);
            if (updateById(update)) {
                transitioned++;
            }
        }

        if (transitioned > 0) {
            log.info("公告状态流转完成，本次共流转 {} 条（发布/过期）", transitioned);
        }
        return transitioned;
    }

    @Override
    public boolean isVisibleTo(SystemNotification notification, Long userId) {
        if (notification == null || notification.getId() == null || userId == null) {
            return false;
        }
        return systemNotificationMapper.countVisibleNotification(notification.getId(), userId) > 0;
    }

    // ==================== 内部方法 ====================

    private SystemNotification getRequiredNotification(Long id) {
        SystemNotification entity = getById(id);
        ThrowUtil.requireNonNull(entity, "通知不存在！");
        return entity;
    }

    private void validatePriority(String priority) {
        ThrowUtil.throwIf(!NotificationPriority.isValid(priority), "通知优先级非法！");
    }

    /**
     * 解析发布范围规则段：优先 targetRules（一段段规则叠加），否则把旧参数（targetType/targetIds）转换为单段规则
     */
    private List<NotificationTargetRuleDTO> resolveTargetRules(String targetTypeCode, List<Long> legacyTargetIds,
                                                               List<NotificationTargetRuleDTO> ruleDtos) {
        if (CollUtil.isNotEmpty(ruleDtos)) {
            return normalizeRuleSegments(ruleDtos);
        }
        NotificationTargetType legacy = NotificationTargetType.of(targetTypeCode);
        ThrowUtil.throwIf(legacy == null || legacy == NotificationTargetType.RULES, "发布范围规则不能为空！");
        List<Long> ids = legacy == NotificationTargetType.ALL
                ? Collections.emptyList()
                : CollectionUtils.normalizeBatchIds(legacyTargetIds);
        NotificationTargetRuleDTO rule = NotificationTargetRuleDTO.builder()
                .mode(MODE_INCLUDE)
                .targetType(legacy.getCode())
                .ids(ids)
                .build();
        validateRuleSegment(rule);
        return List.of(rule);
    }

    private List<NotificationTargetRuleDTO> normalizeRuleSegments(List<NotificationTargetRuleDTO> ruleDtos) {
        ThrowUtil.throwIf(ruleDtos.size() > 20, "规则段数不能超过20！");
        List<NotificationTargetRuleDTO> normalized = new ArrayList<>(ruleDtos.size());
        for (NotificationTargetRuleDTO source : ruleDtos) {
            String mode = StrUtil.trimToEmpty(source.getMode()).toUpperCase(Locale.ROOT);
            if (StrUtil.isBlank(mode)) {
                mode = MODE_INCLUDE;
            }
            NotificationTargetRuleDTO rule = NotificationTargetRuleDTO.builder()
                    .mode(mode)
                    .targetType(StrUtil.trimToEmpty(source.getTargetType()).toUpperCase(Locale.ROOT))
                    .ids(source.getIds())
                    .build();
            validateRuleSegment(rule);
            normalized.add(rule);
        }
        return normalized;
    }

    private void validateRuleSegment(NotificationTargetRuleDTO rule) {
        ThrowUtil.throwIf(!(MODE_INCLUDE.equals(rule.getMode()) || MODE_EXCLUDE.equals(rule.getMode())),
                "规则方式非法！");
        NotificationTargetType targetType = NotificationTargetType.of(rule.getTargetType());
        ThrowUtil.throwIf(targetType == null || targetType == NotificationTargetType.RULES, "规则目标类型非法！");
        if (targetType == NotificationTargetType.ALL) {
            rule.setIds(Collections.emptyList());
            return;
        }
        ThrowUtil.requireNonEmpty(rule.getIds(), "规则「" + targetType.getName() + "」的目标不能为空！");
        Set<Long> targetIdSet = new LinkedHashSet<>(rule.getIds());
        rule.setIds(new ArrayList<>(targetIdSet));
        if (targetType == NotificationTargetType.ROLE) {
            validateRoleTargets(targetIdSet);
            return;
        }
        validateUserTargets(targetIdSet);
    }

    /**
     * 将规则段写入主表：目标类型统一为 RULES，并记录「全体成员段」的存在性（供可见性 SQL 使用）
     */
    private void applyTargetRules(SystemNotification entity, List<NotificationTargetRuleDTO> rules) {
        entity.setTargetType(NotificationTargetType.RULES.getCode());
        entity.setTargetRules(serializeRules(rules));
        boolean includeAll = rules.stream().anyMatch(rule -> MODE_INCLUDE.equals(rule.getMode())
                && NotificationTargetType.ALL.getCode().equals(rule.getTargetType()));
        boolean excludeAll = rules.stream().anyMatch(rule -> MODE_EXCLUDE.equals(rule.getMode())
                && NotificationTargetType.ALL.getCode().equals(rule.getTargetType()));
        entity.setTargetIncludeAll(includeAll ? 1 : 0);
        entity.setTargetExcludeAll(excludeAll ? 1 : 0);
    }

    private String serializeRules(List<NotificationTargetRuleDTO> rules) {
        if (CollUtil.isEmpty(rules)) {
            return null;
        }
        return JSONUtil.toJsonStr(rules);
    }

    private List<NotificationTargetRuleDTO> parseRules(String json) {
        if (StrUtil.isBlank(json)) {
            return Collections.emptyList();
        }
        try {
            return JSONUtil.toList(json, NotificationTargetRuleDTO.class);
        } catch (Exception e) {
            log.warn("通知发布范围规则 JSON 解析失败: {}", json, e);
            return Collections.emptyList();
        }
    }

    private void validateRoleTargets(Set<Long> roleIds) {
        List<SystemRole> roles = systemRoleService.listByIds(roleIds);
        ThrowUtil.throwIf(roles.size() != roleIds.size(), "存在无效角色，无法创建通知！");
        boolean hasInvalidRole = roles.stream().anyMatch(role -> !CommonStatusEnum.isEnable(role.getStatus()));
        ThrowUtil.throwIf(hasInvalidRole, "存在未启用角色，无法创建通知！");
    }

    private void validateUserTargets(Set<Long> userIds) {
        List<SystemUsers> users = systemUsersService.listByIds(userIds);
        ThrowUtil.throwIf(users.size() != userIds.size(), "存在无效用户，无法创建通知！");
        boolean hasDisabledUser = users.stream().anyMatch(user -> !CommonStatusEnum.isEnable(user.getStatus()));
        ThrowUtil.throwIf(hasDisabledUser, "存在未启用用户，无法创建通知！");
    }

    /**
     * 摘要留空时从正文剥离 HTML 标签并截取开头一段（最多 120 字）
     */
    private String resolveSummary(String summary, String content) {
        if (StrUtil.isNotBlank(summary)) {
            return summary.trim();
        }
        if (content == null) {
            return null;
        }
        String plainText = content.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        if (plainText.isEmpty()) {
            return null;
        }
        return plainText.length() > 120 ? plainText.substring(0, 120) : plainText;
    }

    private String normalizeNotificationLink(String link) {
        String normalized = StrUtil.trimToNull(link);
        if (normalized == null) {
            return null;
        }
        ThrowUtil.throwIf(!UrlValidationUtils.isInternalRouteOrHttpUrl(normalized),
                "通知跳转链接必须是内部绝对路由或 HTTP(S) 地址！");
        return normalized;
    }

    private Integer resolveCreateStatus(Integer status) {
        Integer normalized = status == null ? STATUS_DRAFT : status;
        ThrowUtil.throwIf(!(ObjUtil.equal(normalized, STATUS_DRAFT)
                        || ObjUtil.equal(normalized, STATUS_PUBLISHED)
                        || ObjUtil.equal(normalized, STATUS_SCHEDULED)),
                "新建通知状态仅支持草稿、立即发布或定时发布！");
        return normalized;
    }

    private LocalDateTime resolvePublishStartTime(Integer status, String startText) {
        if (StrUtil.isBlank(startText)) {
            ThrowUtil.throwIf(ObjUtil.equal(status, STATUS_SCHEDULED), "定时发布开始时间不能为空！");
            return null;
        }
        LocalDateTime startTime;
        try {
            startTime = LocalDateTimeUtil.of(DateUtil.parse(startText.trim()));
        } catch (Exception e) {
            throw new IllegalArgumentException("定时发布开始时间格式不正确！");
        }
        ThrowUtil.throwIf(ObjUtil.equal(status, STATUS_SCHEDULED) && !startTime.isAfter(LocalDateTime.now()),
                "定时发布开始时间必须晚于当前时间！");
        return startTime;
    }

    private LocalDateTime resolvePublishEndTime(LocalDateTime startTime, String endText) {
        if (StrUtil.isBlank(endText)) {
            return null;
        }
        LocalDateTime endTime;
        try {
            endTime = LocalDateTimeUtil.of(DateUtil.parse(endText.trim()));
        } catch (Exception e) {
            throw new IllegalArgumentException("过期时间格式不正确！");
        }
        ThrowUtil.throwIf(!endTime.isAfter(startTime == null ? LocalDateTime.now() : startTime),
                "过期时间必须晚于开始时间！");
        return endTime;
    }

    private Integer normalizeRange(Integer value, int max, String label) {
        Integer normalized = value == null ? 0 : value;
        ThrowUtil.throwIf(normalized < 0 || normalized > max, label + "取值非法！");
        return normalized;
    }

    /**
     * 归一化展示渠道：非法值拒绝，重复值去重，空选择回落到仅公告栏。
     * 公告栏是通知中心的基础列表面，任何通知都应至少出现在公告栏。
     */
    private String resolveDeliverChannels(List<String> channels) {
        if (CollUtil.isEmpty(channels)) {
            return NotificationChannel.join(null);
        }
        for (String channel : channels) {
            ThrowUtil.throwIf(NotificationChannel.of(channel) == null, "展示渠道非法：" + channel);
        }
        return NotificationChannel.join(channels);
    }

    /**
     * 归一化发布提醒渠道：只接受容器内真实存在的投递器渠道；
     * 未传（null）时默认站内信，显式传空串表示「不发送发布提醒」。
     */
    private String normalizeRemindChannels(String channels) {
        if (channels == null) {
            return REMIND_CHANNEL_DEFAULT;
        }
        Set<String> supported = supportedRemindChannels();
        Set<String> normalized = new LinkedHashSet<>();
        for (String channel : StrUtil.split(channels.trim(), ',')) {
            String value = StrUtil.trimToEmpty(channel).toUpperCase(Locale.ROOT);
            if (value.isEmpty()) {
                continue;
            }
            ThrowUtil.throwIf(!supported.contains(value), "发布提醒渠道非法或未启用：" + channel);
            normalized.add(value);
        }
        return String.join(",", normalized);
    }

    /** 当前容器中已注册的发布提醒渠道，与 DB 中可选项保持一致。 */
    private Set<String> supportedRemindChannels() {
        return reminderSenders.stream()
                .map(NotificationReminderSender::channel)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private List<NotificationAttachmentDTO> normalizeAttachments(List<NotificationAttachmentDTO> attachments) {
        if (CollUtil.isEmpty(attachments)) {
            return Collections.emptyList();
        }
        attachments.forEach(item -> {
            String url = StrUtil.trimToEmpty(item.getUrl());
            ThrowUtil.throwIf(!UrlValidationUtils.isInternalRouteOrHttpUrl(url),
                    "附件地址必须是内部路由或 HTTP(S) 地址！");
            item.setUrl(url);
            item.setName(StrUtil.trimToEmpty(item.getName()));
        });
        return attachments;
    }

    private String serializeAttachments(List<NotificationAttachmentDTO> attachments) {
        if (CollUtil.isEmpty(attachments)) {
            return null;
        }
        return JSONUtil.toJsonStr(attachments);
    }

    private List<NotificationAttachmentDTO> parseAttachments(String json) {
        if (StrUtil.isBlank(json)) {
            return Collections.emptyList();
        }
        try {
            return JSONUtil.toList(json, NotificationAttachmentDTO.class);
        } catch (Exception e) {
            log.warn("通知附件 JSON 解析失败: {}", json, e);
            return Collections.emptyList();
        }
    }

    private void replaceTargets(Long notificationId, List<NotificationTargetRuleDTO> rules) {
        systemNotificationTargetMapper.deleteByNotificationId(notificationId);
        List<SystemNotificationTarget> targets = new ArrayList<>();
        for (NotificationTargetRuleDTO rule : rules) {
            if (NotificationTargetType.ALL.getCode().equals(rule.getTargetType())) {
                continue;
            }
            for (Long targetId : rule.getIds()) {
                targets.add(SystemNotificationTarget.builder()
                        .notificationId(notificationId)
                        .targetId(targetId)
                        .targetType(rule.getTargetType())
                        .mode(rule.getMode())
                        .build());
            }
        }
        if (CollUtil.isNotEmpty(targets)) {
            systemNotificationTargetMapper.insertBatch(targets);
        }
    }

    private Map<Long, List<Long>> loadTargetIds(List<Long> notificationIds) {
        if (CollUtil.isEmpty(notificationIds)) {
            return Collections.emptyMap();
        }
        return systemNotificationTargetMapper.selectByNotificationIds(notificationIds).stream()
                .collect(Collectors.groupingBy(
                        SystemNotificationTarget::getNotificationId,
                        Collectors.mapping(SystemNotificationTarget::getTargetId, Collectors.toList())
                ));
    }

    /**
     * 发布范围筛选：主表 target_type 恒为 RULES，按「规则段实际包含的受众类型」匹配，
     * 让管理端的「目标类型」筛选真正命中数据（否则恒为空）。
     */
    private QueryCondition audienceScopeCondition(String targetTypeCode) {
        NotificationTargetType type = NotificationTargetType.of(targetTypeCode);
        ThrowUtil.throwIf(type == null, "通知目标类型非法！");
        if (NotificationTargetType.RULES == type) {
            return SYSTEM_NOTIFICATION.TARGET_TYPE.eq(NotificationTargetType.RULES.getCode());
        }
        if (NotificationTargetType.ALL == type) {
            QueryCondition includeAll = SYSTEM_NOTIFICATION.TARGET_INCLUDE_ALL.eq(1);
            QueryCondition legacyAll = SYSTEM_NOTIFICATION.TARGET_TYPE.eq(NotificationTargetType.ALL.getCode());
            return bracket(includeAll.or(legacyAll));
        }
        QueryCondition legacyScoped = SYSTEM_NOTIFICATION.TARGET_TYPE.eq(type.getCode());
        QueryCondition segmentHit = com.mybatisflex.core.query.QueryMethods.exists(includedTargetSegment(type.getCode()));
        return bracket(legacyScoped.or(segmentHit));
    }

    /** 规则段中是否存在指定受众类型的「包含」明细。 */
    private QueryWrapper includedTargetSegment(String targetTypeCode) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET)
                .where(SYSTEM_NOTIFICATION_TARGET.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION.ID))
                .and(SYSTEM_NOTIFICATION_TARGET.MODE.eq(MODE_INCLUDE))
                .and(SYSTEM_NOTIFICATION_TARGET.TARGET_TYPE.eq(targetTypeCode));
    }

    private void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
            return;
        }
        task.run();
    }

    /**
     * 按通知配置的发布提醒渠道逐个投递；未注册投递器的渠道在保存阶段即被拒绝，
     * 因此这里不会出现「静默忽略」的无效配置。
     */
    private void dispatchReminders(SystemNotification notification) {
        String stored = notification.getRemindChannels() == null
                ? REMIND_CHANNEL_DEFAULT : notification.getRemindChannels();
        List<String> channels = StrUtil.split(stored, ',').stream()
                .map(channel -> StrUtil.trimToEmpty(channel).toUpperCase(Locale.ROOT))
                .filter(channel -> !channel.isEmpty())
                .toList();
        if (channels.isEmpty()) {
            return;
        }
        Map<String, NotificationReminderSender> senders = reminderSenders.stream()
                .collect(Collectors.toMap(NotificationReminderSender::channel, sender -> sender, (left, right) -> left));
        for (String channel : channels) {
            NotificationReminderSender sender = senders.get(channel);
            if (sender == null) {
                continue;
            }
            try {
                sender.remind(notification);
            } catch (Exception e) {
                log.warn("通知发布提醒发送失败, channel={}, notificationId={}", channel, notification.getId(), e);
            }
        }
    }

    private QuerySystemNotificationVO toQueryVO(SystemNotification entity, List<Long> targetIds) {
        QuerySystemNotificationVO vo = SystemNotificationConvert.INSTANCE.toQueryVO(entity);
        vo.setTargetIds(targetIds);
        vo.setTargetRules(parseRules(entity.getTargetRules()));
        vo.setAttachments(parseAttachments(entity.getAttachments()));
        vo.setDeliverChannels(parseChannels(entity.getDeliverChannels()));
        return vo;
    }

    private FindSystemNotificationVO toFindVO(SystemNotification entity, List<Long> targetIds) {
        FindSystemNotificationVO vo = SystemNotificationConvert.INSTANCE.toFindVO(entity);
        vo.setTargetIds(targetIds);
        vo.setTargetRules(parseRules(entity.getTargetRules()));
        vo.setAttachments(parseAttachments(entity.getAttachments()));
        vo.setDeliverChannels(parseChannels(entity.getDeliverChannels()));
        return vo;
    }

    /** 将存储的渠道串解析为有序渠道码列表，供管理端表单回填与列表展示。 */
    private List<String> parseChannels(String stored) {
        return NotificationChannel.split(stored).stream().map(NotificationChannel::getCode).toList();
    }

}
