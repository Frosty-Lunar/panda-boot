package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.vo.notification.FindSystemNotificationVO;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.domain.vo.notification.NotificationReceiptStatsVO;
import com.panda.system.domain.vo.notification.QuerySystemNotificationVO;
import com.mybatisflex.core.service.IService;

import java.util.List;

/**
 * 系统通知 Service
 * <p>
 * 提供 admin 端 CRUD 以及面向接收者的可见通知查询（惰性展开）能力。
 *
 * @author panda
 */
public interface SystemNotificationService extends IService<SystemNotification> {

    // ==================== Admin CRUD ====================

    Boolean createNotification(AddSystemNotificationDTO dto);

    Boolean updateNotification(Long id, UpdateSystemNotificationDTO dto);

    Boolean updateNotificationStatus(Long id, Integer status);

    Boolean deleteNotification(Long id);

    PageResult<QuerySystemNotificationVO> pageNotifications(QuerySystemNotificationDTO dto);

    FindSystemNotificationVO getNotification(Long id);

    /**
     * 回执统计：应回执人数按当前受众规则实时计算，已回执人数取用户明细表回执时间非空的行数。
     *
     * @param id 通知ID
     * @return 回执统计（含总数与已回执数）
     */
    NotificationReceiptStatsVO getReceiptStats(Long id);

    // ==================== 接收者侧能力（PR2 复用） ====================

    /**
     * 拉取当前用户需要登录弹窗展示的公告
     * <p>
     * 条件：已发布 + 投递渠道含 POPUP + 未读（含需确认已读的未读项）
     *
     * @param userId 接收者用户ID
     * @param limit  条数限制，1~20
     * @return 弹窗公告列表（附件已解析）
     */
    List<NotificationItemVO> listMyPopups(Long userId, int limit);

    /**
     * 拉取置顶区公告：投递渠道含 PINNED，无论已读与否都固定展示在公告栏顶部
     *
     * @param userId 接收者用户ID
     * @param limit  条数限制，1~20
     * @return 置顶公告列表
     */
    List<NotificationItemVO> listMyPinned(Long userId, int limit);

    /**
     * 拉取顶部横幅公告：投递渠道含 BANNER，按优先级与时间倒序
     *
     * @param userId 接收者用户ID
     * @param limit  条数限制，1~10
     * @return 横幅公告列表
     */
    List<NotificationItemVO> listMyBanners(Long userId, int limit);

    /**
     * 公告状态自动流转（每分钟调度）：
     * 1. 未发布（status=3）且到达开始时间 → 已发布并推送；
     * 2. 未发布（status=3）且已过结束时间（错过窗口）→ 已过期；
     * 3. 已发布（status=1）且到达结束时间 → 已过期。
     *
     * @return 本次状态流转的公告数量
     */
    int publishDueScheduledNotifications();

    /**
     * 判断通知是否对指定用户可见
     * <p>
     * 受众模型：targetType=ALL 全部可见；USER 命中 userId；ROLE 命中用户角色
     *
     * @param notification 通知实体
     * @param userId       接收者用户ID
     * @return true 可见 / false 不可见
     */
    boolean isVisibleTo(SystemNotification notification, Long userId);
}
