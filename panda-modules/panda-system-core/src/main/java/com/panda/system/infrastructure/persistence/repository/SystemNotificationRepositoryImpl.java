package com.panda.system.infrastructure.persistence.repository;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.entity.PageResult;
import com.panda.common.enums.NotificationChannel;
import com.panda.common.enums.NotificationTargetType;
import com.panda.common.util.ThrowUtil;
import com.panda.framework.query.AdvancedQueryBuilder;
import com.panda.framework.repository.AbstractRepositoryImpl;
import com.panda.system.application.assembler.SystemNotificationAssembler;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.repository.SystemNotificationRepository;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemNotificationDO;
import com.panda.system.infrastructure.persistence.mapper.SystemNotificationMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.panda.framework.query.AdvancedQueryBuilder.FieldSpec;
import static com.panda.framework.query.AdvancedQueryBuilder.FieldType;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemNotificationDOTableDef.SYSTEM_NOTIFICATION_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemNotificationTargetDOTableDef.SYSTEM_NOTIFICATION_TARGET_DO;
import static com.mybatisflex.core.query.QueryMethods.bracket;
import static com.mybatisflex.core.query.QueryMethods.exists;

/**
 * 系统通知仓储实现：可见性与受众口径的重查询全部下推至 {@link SystemNotificationMapper}。
 */
@Repository
public class SystemNotificationRepositoryImpl
        extends AbstractRepositoryImpl<SystemNotification, SystemNotificationDO, SystemNotificationMapper>
        implements SystemNotificationRepository {

    private static final Map<String, FieldSpec> NOTIFICATION_ADVANCED_FIELDS = Map.of(
            "title", new FieldSpec(SYSTEM_NOTIFICATION_DO.TITLE, FieldType.TEXT),
            "category", new FieldSpec(SYSTEM_NOTIFICATION_DO.CATEGORY, FieldType.TEXT),
            "priority", new FieldSpec(SYSTEM_NOTIFICATION_DO.PRIORITY, FieldType.TEXT),
            "targetType", new FieldSpec(SYSTEM_NOTIFICATION_DO.TARGET_TYPE, FieldType.TEXT),
            "status", new FieldSpec(SYSTEM_NOTIFICATION_DO.STATUS, FieldType.NUMBER),
            "readRequired", new FieldSpec(SYSTEM_NOTIFICATION_DO.READ_REQUIRED, FieldType.NUMBER),
            "createTime", new FieldSpec(SYSTEM_NOTIFICATION_DO.CREATE_TIME, FieldType.DATETIME),
            "publishTime", new FieldSpec(SYSTEM_NOTIFICATION_DO.PUBLISH_TIME, FieldType.DATETIME)
    );

    private static final Integer STATUS_PUBLISHED = 1;
    private static final Integer STATUS_SCHEDULED = 3;
    private static final String MODE_INCLUDE = "INCLUDE";

    public SystemNotificationRepositoryImpl(SystemNotificationMapper mapper) {
        super(mapper);
    }

    @Override
    protected SystemNotificationDO toDO(SystemNotification entity) {
        return SystemNotificationAssembler.INSTANCE.toDO(entity);
    }

    @Override
    protected SystemNotification toEntity(SystemNotificationDO dataObject) {
        return SystemNotificationAssembler.INSTANCE.toEntity(dataObject);
    }

    @Override
    public PageResult<SystemNotification> page(QuerySystemNotificationDTO query) {
        QueryWrapper wrapper = QueryWrapper.create()
                .where(SYSTEM_NOTIFICATION_DO.TITLE.like(query.getTitle()).when(StrUtil.isNotBlank(query.getTitle())))
                .and(SYSTEM_NOTIFICATION_DO.CATEGORY.eq(query.getCategory()).when(StrUtil.isNotBlank(query.getCategory())))
                .and(SYSTEM_NOTIFICATION_DO.PRIORITY.eq(query.getPriority()).when(StrUtil.isNotBlank(query.getPriority())))
                .and(SYSTEM_NOTIFICATION_DO.STATUS.eq(query.getStatus()).when(ObjUtil.isNotEmpty(query.getStatus())))
                .and(SYSTEM_NOTIFICATION_DO.CREATE_TIME.ge(query.getStartCreateTime()).when(ObjUtil.isNotEmpty(query.getStartCreateTime())))
                .and(SYSTEM_NOTIFICATION_DO.CREATE_TIME.le(query.getEndCreateTime()).when(ObjUtil.isNotEmpty(query.getEndCreateTime())))
                .orderBy(SYSTEM_NOTIFICATION_DO.CREATE_TIME, false);
        if (StrUtil.isNotBlank(query.getTargetType())) {
            wrapper.and(audienceScopeCondition(query.getTargetType()));
        }
        AdvancedQueryBuilder.apply(wrapper, query.getAdvancedQuery(), NOTIFICATION_ADVANCED_FIELDS);

        Page<SystemNotificationDO> page = mapper.paginate(new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        List<SystemNotification> records = page.getRecords().stream().map(this::toEntity).toList();
        return new PageResult<>(records, page.getTotalRow());
    }

    @Override
    public List<SystemNotification> listDueScheduled(LocalDateTime now) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_NOTIFICATION_DO.STATUS.eq(STATUS_SCHEDULED))
                        .and(SYSTEM_NOTIFICATION_DO.PUBLISH_TIME.isNotNull())
                        .and(SYSTEM_NOTIFICATION_DO.PUBLISH_TIME.le(now))
                        .orderBy(SYSTEM_NOTIFICATION_DO.PUBLISH_TIME.asc(), SYSTEM_NOTIFICATION_DO.ID.asc()))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public List<SystemNotification> listExpired(LocalDateTime now) {
        return mapper.selectListByQuery(QueryWrapper.create()
                        .where(SYSTEM_NOTIFICATION_DO.STATUS.eq(STATUS_PUBLISHED))
                        .and(SYSTEM_NOTIFICATION_DO.PUBLISH_END_TIME.isNotNull())
                        .and(SYSTEM_NOTIFICATION_DO.PUBLISH_END_TIME.le(now)))
                .stream().map(this::toEntity).toList();
    }

    @Override
    public long countAudience(Long notificationId, boolean includeAll, boolean excludeAll) {
        return mapper.countAudience(notificationId, includeAll, excludeAll);
    }

    @Override
    public long countReceipts(Long notificationId) {
        return mapper.countReceipts(notificationId);
    }

    @Override
    public List<NotificationItemVO> selectChannelItems(Long userId, NotificationChannel channel, Boolean isRead, int limit) {
        return mapper.selectChannelItems(userId, channel, isRead, limit);
    }

    @Override
    public long countVisibleNotification(Long notificationId, Long userId) {
        return mapper.countVisibleNotification(notificationId, userId);
    }

    @Override
    public List<NotificationItemVO> selectVisibleItems(Long userId, Boolean isRead, String priority, String channel,
                                                       Integer offset, Integer limit) {
        return mapper.selectVisibleItems(userId, isRead, priority, channel, offset, limit);
    }

    @Override
    public long countVisibleItems(Long userId, Boolean isRead, String priority, String channel) {
        return mapper.countVisibleItems(userId, isRead, priority, channel);
    }

    @Override
    public List<Long> selectVisibleIds(Long userId, Boolean isRead, int limit) {
        return mapper.selectVisibleIds(userId, isRead, limit);
    }

    /**
     * 发布范围筛选：主表 target_type 恒为 RULES，按「规则段实际包含的受众类型」匹配，
     * 让管理端的「目标类型」筛选真正命中数据（否则恒为空）。
     */
    private QueryCondition audienceScopeCondition(String targetTypeCode) {
        NotificationTargetType type = NotificationTargetType.of(targetTypeCode);
        ThrowUtil.throwIf(type == null, "通知目标类型非法！");
        if (NotificationTargetType.RULES == type) {
            return SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq(NotificationTargetType.RULES.getCode());
        }
        if (NotificationTargetType.ALL == type) {
            QueryCondition includeAll = SYSTEM_NOTIFICATION_DO.TARGET_INCLUDE_ALL.eq(1);
            QueryCondition legacyAll = SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq(NotificationTargetType.ALL.getCode());
            return bracket(includeAll.or(legacyAll));
        }
        QueryCondition legacyScoped = SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq(type.getCode());
        QueryCondition segmentHit = exists(includedTargetSegment(type.getCode()));
        return bracket(legacyScoped.or(segmentHit));
    }

    /** 规则段中是否存在指定受众类型的「包含」明细。 */
    private QueryWrapper includedTargetSegment(String targetTypeCode) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq(MODE_INCLUDE))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq(targetTypeCode));
    }
}
