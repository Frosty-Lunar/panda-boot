package com.panda.system.infrastructure.persistence.mapper;

import cn.hutool.core.text.CharSequenceUtil;
import com.panda.common.enums.NotificationChannel;
import com.panda.system.infrastructure.persistence.dataobject.SystemNotificationDO;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.ArrayList;
import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemNotificationDOTableDef.SYSTEM_NOTIFICATION_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemNotificationTargetDOTableDef.SYSTEM_NOTIFICATION_TARGET_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemRoleDOTableDef.SYSTEM_ROLE_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserNotificationDOTableDef.SYSTEM_USER_NOTIFICATION_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUserRoleDOTableDef.SYSTEM_USER_ROLE_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemUsersDOTableDef.SYSTEM_USERS_DO;
import static com.mybatisflex.core.query.QueryMethods.bracket;
import static com.mybatisflex.core.query.QueryMethods.case_;
import static com.mybatisflex.core.query.QueryMethods.exists;
import static com.mybatisflex.core.query.QueryMethods.notExists;

@Mapper
public interface SystemNotificationMapper extends BaseMapper<SystemNotificationDO> {

    /**
     * 可见通知列表：受众、已读状态、优先级、展示渠道全部下推到数据库，offset/limit 为 null 时不分页。
     *
     * @param channel 展示渠道码，空或非法表示不按渠道筛选
     */
    default List<NotificationItemVO> selectVisibleItems(Long userId, Boolean isRead, String priority,
                                                        String channel, Integer offset, Integer limit) {
        QueryWrapper wrapper = visibleWrapper(userId, isRead, priority, NotificationChannel.of(channel))
                .select(itemColumns(false))
                .orderBy(SYSTEM_NOTIFICATION_DO.CREATE_TIME.desc(), SYSTEM_NOTIFICATION_DO.ID.desc());
        if (limit != null) {
            wrapper.limit(limit);
            if (offset != null) {
                wrapper.offset(offset);
            }
        }
        return selectListByQueryAs(wrapper, NotificationItemVO.class);
    }

    default long countVisibleItems(Long userId, Boolean isRead, String priority, String channel) {
        return selectCountByQuery(visibleWrapper(userId, isRead, priority, NotificationChannel.of(channel)));
    }

    default List<Long> selectVisibleIds(Long userId, Boolean isRead, int limit) {
        return selectListByQueryAs(visibleWrapper(userId, isRead, null, null)
                .select(SYSTEM_NOTIFICATION_DO.ID)
                .orderBy(SYSTEM_NOTIFICATION_DO.CREATE_TIME.desc(), SYSTEM_NOTIFICATION_DO.ID.desc())
                .limit(limit), Long.class);
    }

    default long countVisibleNotification(Long notificationId, Long userId) {
        return selectCountByQuery(visibleWrapper(userId, null, null, null)
                .and(SYSTEM_NOTIFICATION_DO.ID.eq(notificationId)));
    }

    /**
     * 指定投递面的公告：登录弹窗（POPUP，通常再叠加未读）、置顶（PINNED）、顶部横幅（BANNER）。
     * <p>
     * 三者可见性与排序口径一致（已发布 + 受众命中 + 未删除，按创建时间倒序），
     * 仅按渠道码做包含匹配区分投递面；limit 由调用方按投递面裁剪。
     * 附件原始 JSON 一并取回但 {@code @JsonIgnore}，由 Service 解析为 attachmentList。
     */
    default List<NotificationItemVO> selectChannelItems(Long userId, NotificationChannel channel,
                                                        Boolean isRead, int limit) {
        return selectListByQueryAs(visibleWrapper(userId, isRead, null, channel)
                .select(itemColumns(true))
                .orderBy(SYSTEM_NOTIFICATION_DO.CREATE_TIME.desc(), SYSTEM_NOTIFICATION_DO.ID.desc())
                .limit(limit), NotificationItemVO.class);
    }

    /**
     * 应回执人数：与可见性同口径的启用账号数（ALL 直通，规则段包含/排除叠加）。
     * <p>
     * 通过把受众条件从「当前账号」改为「system_users.id」上的相关子查询，
     * 得到与 {@link #countVisibleNotification} 完全一致的受众口径，避免统计与可见性漂移。
     */
    default long countAudience(Long notificationId, boolean includeAll, boolean excludeAll) {
        if (excludeAll) {
            return 0L;
        }
        QueryWrapper wrapper = QueryWrapper.create()
                .from(SYSTEM_USERS_DO)
                .where(SYSTEM_USERS_DO.STATUS.eq(0));
        if (!includeAll) {
            wrapper.and(bracket(
                    exists(audienceIncludeUserSegment(notificationId))
                            .or(exists(audienceIncludeRoleSegment(notificationId)))
            ));
        }
        wrapper.and(notExists(audienceExcludeUserSegment(notificationId)))
                .and(notExists(audienceExcludeRoleSegment(notificationId)));
        return selectCountByQuery(wrapper);
    }

    /** 已回执人数：当前用户明细表中该通知回执时间非空的行数。 */
    default long countReceipts(Long notificationId) {
        if (notificationId == null) {
            return 0L;
        }
        return selectCountByQuery(QueryWrapper.create()
                .from(SYSTEM_USER_NOTIFICATION_DO)
                .where(SYSTEM_USER_NOTIFICATION_DO.NOTIFICATION_ID.eq(notificationId))
                .and(SYSTEM_USER_NOTIFICATION_DO.RECEIPT_TIME.isNotNull()));
    }

    /**
     * 当前后台账号可见的已发布通知及其个人状态。
     * <p>
     * USER 与 ROLE 受众必须分别匹配，不能因账号ID和角色ID相同而交叉命中。
     * RULES：规则段组合——命中任一「包含」段且未命中任何「排除」段。
     * isRead/priority/channel 均为可选筛选，null 表示不筛选。
     */
    private QueryWrapper visibleWrapper(Long userId, Boolean isRead, String priority, NotificationChannel channel) {
        QueryWrapper wrapper = QueryWrapper.create()
                .leftJoin(SYSTEM_USER_NOTIFICATION_DO)
                .on(SYSTEM_USER_NOTIFICATION_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID)
                        .and(SYSTEM_USER_NOTIFICATION_DO.USER_ID.eq(userId)))
                .where(SYSTEM_NOTIFICATION_DO.STATUS.eq(1))
                .and(visibleAudienceCondition(userId))
                .and(SYSTEM_USER_NOTIFICATION_DO.REMOVED_TIME.isNull());
        if (Boolean.TRUE.equals(isRead)) {
            wrapper.and(SYSTEM_USER_NOTIFICATION_DO.READ_TIME.isNotNull());
        } else if (Boolean.FALSE.equals(isRead)) {
            wrapper.and(SYSTEM_USER_NOTIFICATION_DO.READ_TIME.isNull());
        }
        if (CharSequenceUtil.isNotBlank(priority)) {
            wrapper.and(SYSTEM_NOTIFICATION_DO.PRIORITY.eq(priority));
        }
        if (channel != null) {
            // 渠道码为固定枚举（BOARD/POPUP/BANNER/PINNED）且互不为子串，
            // 对逗号分隔集合做 LIKE 包含匹配不会误命中；like() 自身补齐两侧 %。
            wrapper.and(SYSTEM_NOTIFICATION_DO.DELIVER_CHANNELS.like(channel.getCode()));
        }
        return wrapper;
    }

    /** 通知项投影，与 {@link NotificationItemVO} 字段一一对应；附件原始 JSON 仅渠道查询需要。 */
    private List<QueryColumn> itemColumns(boolean withAttachments) {
        List<QueryColumn> columns = new ArrayList<>(12);
        columns.add(SYSTEM_NOTIFICATION_DO.ID);
        columns.add(SYSTEM_NOTIFICATION_DO.TITLE);
        columns.add(SYSTEM_NOTIFICATION_DO.CONTENT.as("message"));
        columns.add(SYSTEM_NOTIFICATION_DO.PRIORITY);
        columns.add(SYSTEM_NOTIFICATION_DO.LINK);
        columns.add(SYSTEM_NOTIFICATION_DO.DELIVER_CHANNELS);
        columns.add(SYSTEM_NOTIFICATION_DO.READ_REQUIRED);
        columns.add(case_().when(SYSTEM_USER_NOTIFICATION_DO.READ_TIME.isNull()).then(0).else_(1).end().as("isRead"));
        columns.add(SYSTEM_USER_NOTIFICATION_DO.READ_TIME.as("readTime"));
        columns.add(SYSTEM_USER_NOTIFICATION_DO.RECEIPT_TIME.as("receiptTime"));
        columns.add(SYSTEM_NOTIFICATION_DO.CREATE_TIME.as("date"));
        if (withAttachments) {
            columns.add(SYSTEM_NOTIFICATION_DO.ATTACHMENTS);
        }
        return columns;
    }

    /** 受众可见性总条件：ALL 直通；USER/ROLE 旧明细命中；RULES 命中包含段且不命中排除段。 */
    private QueryCondition visibleAudienceCondition(Long userId) {
        return bracket(
                SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq("ALL")
                        .or(SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq("USER")
                                .and(exists(legacyUserHit(userId))))
                        .or(SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq("ROLE")
                                .and(exists(legacyRoleHit(userId))))
                        .or(SYSTEM_NOTIFICATION_DO.TARGET_TYPE.eq("RULES")
                                .and(bracket(
                                        SYSTEM_NOTIFICATION_DO.TARGET_INCLUDE_ALL.eq(1)
                                                .or(exists(rulesIncludeUserHit(userId)))
                                                .or(exists(rulesIncludeRoleHit(userId)))
                                )
                                        .and(notExists(rulesExcludeHit(userId)))
                                        .and(SYSTEM_NOTIFICATION_DO.TARGET_EXCLUDE_ALL.eq(0))
                                ))
        );
    }

    /** 旧模式（target_type=USER）：明细行直接匹配当前账号。 */
    private QueryWrapper legacyUserHit(Long userId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID.eq(userId));
    }

    /** 旧模式（target_type=ROLE）：明细行角色与当前账号的有效角色匹配。 */
    private QueryWrapper legacyRoleHit(Long userId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .innerJoin(SYSTEM_USER_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID))
                .innerJoin(SYSTEM_ROLE_DO).on(SYSTEM_ROLE_DO.ID.eq(SYSTEM_USER_ROLE_DO.ROLE_ID))
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID))
                .and(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId))
                .and(SYSTEM_ROLE_DO.STATUS.eq(0));
    }

    /** 规则模式包含段：指定用户命中。 */
    private QueryWrapper rulesIncludeUserHit(Long userId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("INCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("USER"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID.eq(userId));
    }

    /** 规则模式包含段：指定角色与当前账号的有效角色匹配。 */
    private QueryWrapper rulesIncludeRoleHit(Long userId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .innerJoin(SYSTEM_USER_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID))
                .innerJoin(SYSTEM_ROLE_DO).on(SYSTEM_ROLE_DO.ID.eq(SYSTEM_USER_ROLE_DO.ROLE_ID))
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("INCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("ROLE"))
                .and(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId))
                .and(SYSTEM_ROLE_DO.STATUS.eq(0));
    }

    /** 规则模式排除段：命中任一排除规则则对当前用户不可见。 */
    private QueryWrapper rulesExcludeHit(Long userId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(SYSTEM_NOTIFICATION_DO.ID))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("EXCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("USER")
                        .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID.eq(userId))
                        .or(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("ROLE")
                                .and(exists(excludedRoleMembership(userId)))));
    }

    /** 排除段中的角色与当前账号的有效角色匹配。 */
    private QueryWrapper excludedRoleMembership(Long userId) {
        return QueryWrapper.create()
                .from(SYSTEM_USER_ROLE_DO)
                .innerJoin(SYSTEM_ROLE_DO).on(SYSTEM_ROLE_DO.ID.eq(SYSTEM_USER_ROLE_DO.ROLE_ID))
                .where(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID))
                .and(SYSTEM_USER_ROLE_DO.USER_ID.eq(userId))
                .and(SYSTEM_ROLE_DO.STATUS.eq(0));
    }

    /** 受众包含段：指定用户（与 system_users.id 相关）。 */
    private QueryWrapper audienceIncludeUserSegment(Long notificationId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(notificationId))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("INCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("USER"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID.eq(SYSTEM_USERS_DO.ID));
    }

    /** 受众包含段：指定角色的有效成员（与 system_users.id 相关）。 */
    private QueryWrapper audienceIncludeRoleSegment(Long notificationId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .innerJoin(SYSTEM_USER_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID))
                .innerJoin(SYSTEM_ROLE_DO).on(SYSTEM_ROLE_DO.ID.eq(SYSTEM_USER_ROLE_DO.ROLE_ID))
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(notificationId))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("INCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("ROLE"))
                .and(SYSTEM_USER_ROLE_DO.USER_ID.eq(SYSTEM_USERS_DO.ID))
                .and(SYSTEM_ROLE_DO.STATUS.eq(0));
    }

    /** 受众排除段：指定用户。 */
    private QueryWrapper audienceExcludeUserSegment(Long notificationId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(notificationId))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("EXCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("USER"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID.eq(SYSTEM_USERS_DO.ID));
    }

    /** 受众排除段：指定角色的有效成员。 */
    private QueryWrapper audienceExcludeRoleSegment(Long notificationId) {
        return QueryWrapper.create()
                .from(SYSTEM_NOTIFICATION_TARGET_DO)
                .innerJoin(SYSTEM_USER_ROLE_DO).on(SYSTEM_USER_ROLE_DO.ROLE_ID.eq(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_ID))
                .innerJoin(SYSTEM_ROLE_DO).on(SYSTEM_ROLE_DO.ID.eq(SYSTEM_USER_ROLE_DO.ROLE_ID))
                .where(SYSTEM_NOTIFICATION_TARGET_DO.NOTIFICATION_ID.eq(notificationId))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.MODE.eq("EXCLUDE"))
                .and(SYSTEM_NOTIFICATION_TARGET_DO.TARGET_TYPE.eq("ROLE"))
                .and(SYSTEM_USER_ROLE_DO.USER_ID.eq(SYSTEM_USERS_DO.ID))
                .and(SYSTEM_ROLE_DO.STATUS.eq(0));
    }
}
