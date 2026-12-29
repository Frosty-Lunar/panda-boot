package com.panda.system.application.service;

import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.notification.PageMyNotificationDTO;
import com.panda.system.domain.vo.notification.MyNotificationStatsVO;
import com.panda.system.domain.vo.notification.NotificationItemVO;

import java.util.List;

/**
 * 后台个人通知 Service
 * <p>
 * 提供当前用户拉取/标记已读/删除通知能力，
 * 基于 SystemNotificationService 的受众模型 + user_notification 惰性展开
 *
 * @author panda
 */
public interface UserNotificationService {


    /**
     * 查询当前用户可见通知列表
     *
     * @param userId     用户ID
     * @param onlyUnread 是否只取未读
     * @param limit      条数限制；<=0 使用默认值，最大 200
     * @return 通知项列表（含已读状态）
     */
    List<NotificationItemVO> listMyNotifications(Long userId, boolean onlyUnread, int limit);

    /**
     * 统计当前用户未读通知数量（精确扣减已读）
     *
     * @param userId    用户ID
     * @return 未读数量
     */
    long countMyUnread(Long userId);

    /**
     * 标记单条通知已读（惰性展开：不存在则先 INSERT）
     *
     * @param userId         用户ID
     * @param notificationId 通知ID
     */
    void markAsRead(Long userId, Long notificationId);

    /**
     * 确认必读回执（仅阅读要求=2 的公告可用）
     * <p>
     * 回执会同时补齐已读时间与回执时间，二者都只取首次写入的值，
     * 便于管理端统计「应回执 / 已回执」。
     *
     * @param userId         用户ID
     * @param notificationId 通知ID
     */
    void acknowledgeReceipt(Long userId, Long notificationId);

    /**
     * 标记当前用户所有可见通知为已读
     *
     * @param userId    用户ID
     */
    void markAllAsRead(Long userId);

    /**
     * 删除（软删）单条通知（惰性展开：不存在则先 INSERT）
     *
     * @param userId         用户ID
     * @param notificationId 通知ID
     */
    void removeNotification(Long userId, Long notificationId);

    /**
     * 清空当前用户所有可见通知（批量软删）
     *
     * @param userId    用户ID
     */
    void clearAll(Long userId);

    /**
     * 分页查询当前用户可见通知列表（受众、条件、已读状态和分页均由数据库处理）
     *
     * @param userId    用户ID
     * @param dto       查询与分页参数
     * @return 分页结果
     */
    PageResult<NotificationItemVO> pageMyNotifications(Long userId, PageMyNotificationDTO dto);

    /**
     * 获取当前用户通知统计：未读总数
     *
     * @param userId    用户ID
     * @return 通知统计 VO
     */
    MyNotificationStatsVO getMyStats(Long userId);
}
