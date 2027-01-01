package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import com.panda.common.constant.CommonConstant;
import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.notification.PageMyNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.entity.SystemUserNotification;
import com.panda.system.domain.vo.notification.MyNotificationStatsVO;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.domain.repository.SystemNotificationRepository;
import com.panda.system.domain.repository.SystemUserNotificationRepository;
import com.panda.system.application.service.SystemNotificationService;
import com.panda.system.application.service.UserNotificationService;
import com.panda.common.util.ThrowUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;


/**
 * 用户通知应用服务。通知可见性、读状态过滤、分页和统计均由数据库完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserNotificationServiceImpl implements UserNotificationService {

    private static final int DEFAULT_LIST_LIMIT = 20;
    private static final int MAX_LIST_LIMIT = 200;
    /** 阅读要求：必读并回执 */
    private static final int READ_REQUIRED_RECEIPT = 2;

    private final SystemNotificationService systemNotificationService;
    private final SystemNotificationRepository systemNotificationRepository;
    private final SystemUserNotificationRepository systemUserNotificationRepository;

    @Override
    public List<NotificationItemVO> listMyNotifications(Long userId, boolean onlyUnread, int limit) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        int queryLimit = normalizeListLimit(limit);
        List<NotificationItemVO> items = systemNotificationRepository.selectVisibleItems(
                userId, onlyUnread ? Boolean.FALSE : null, null, null, null, queryLimit
        );
        items.forEach(this::normalizeItem);
        return items;
    }

    @Override
    public long countMyUnread(Long userId) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        return systemNotificationRepository.countVisibleItems(userId, Boolean.FALSE, null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(Long userId, Long notificationId) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        ThrowUtil.requireNonNull(notificationId, "notificationId 不能为空");
        SystemNotification notification = systemNotificationRepository.findById(notificationId);
        ThrowUtil.requireNonNull(notification, "通知不存在");
        ThrowUtil.throwIf(!systemNotificationService.isVisibleTo(notification, userId), "无权操作该通知");

        systemUserNotificationRepository.upsertReadStates(List.of(
                newState(notificationId, userId, LocalDateTime.now(), null)
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acknowledgeReceipt(Long userId, Long notificationId) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        ThrowUtil.requireNonNull(notificationId, "notificationId 不能为空");
        SystemNotification notification = systemNotificationRepository.findById(notificationId);
        ThrowUtil.requireNonNull(notification, "通知不存在");
        ThrowUtil.throwIf(!systemNotificationService.isVisibleTo(notification, userId), "无权操作该通知");
        ThrowUtil.throwIf(!ObjUtil.equal(notification.getReadRequired(), READ_REQUIRED_RECEIPT),
                "该通知无需回执确认");

        LocalDateTime now = LocalDateTime.now();
        systemUserNotificationRepository.upsertReceiptStates(List.of(
                SystemUserNotification.builder()
                        .id(IdUtil.getSnowflakeNextId())
                        .notificationId(notificationId)
                        .userId(userId)
                        .readTime(now)
                        .receiptTime(now)
                        .build()
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAllAsRead(Long userId) {
        applyVisibleStatesInBatches(userId, Boolean.FALSE, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeNotification(Long userId, Long notificationId) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        ThrowUtil.requireNonNull(notificationId, "notificationId 不能为空");
        SystemNotification notification = systemNotificationRepository.findById(notificationId);
        ThrowUtil.requireNonNull(notification, "通知不存在");
        ThrowUtil.throwIf(!systemNotificationService.isVisibleTo(notification, userId), "无权操作该通知");

        systemUserNotificationRepository.upsertRemovedStates(List.of(
                newState(notificationId, userId, null, LocalDateTime.now())
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearAll(Long userId) {
        applyVisibleStatesInBatches(userId, null, false);
    }

    @Override
    public PageResult<NotificationItemVO> pageMyNotifications(Long userId, PageMyNotificationDTO dto) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        ThrowUtil.requireNonNull(dto, "分页参数不能为空");

        long total = systemNotificationRepository.countVisibleItems(
                userId, dto.getIsRead(), dto.getPriority(), dto.getChannel()
        );
        if (total == 0) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        int pageNo = dto.getPageNo();
        int pageSize = dto.getPageSize();
        long offsetValue = (long) (pageNo - 1) * pageSize;
        if (offsetValue >= total) {
            return new PageResult<>(Collections.emptyList(), total);
        }
        int offset = Math.toIntExact(offsetValue);
        List<NotificationItemVO> records = systemNotificationRepository.selectVisibleItems(
                userId, dto.getIsRead(), dto.getPriority(), dto.getChannel(), offset, pageSize
        );
        records.forEach(this::normalizeItem);
        return new PageResult<>(records, total);
    }

    @Override
    public MyNotificationStatsVO getMyStats(Long userId) {
        return MyNotificationStatsVO.builder()
                .unreadCount(countMyUnread(userId))
                .build();
    }

    /**
     * Repeatedly fetches the first bounded page. Each successful state upsert removes those rows
     * from the next query, so no offset is needed and memory/SQL statement size stay bounded.
     */
    private void applyVisibleStatesInBatches(Long userId, Boolean isRead, boolean markRead) {
        ThrowUtil.requireNonNull(userId, "userId 不能为空");
        while (true) {
            List<Long> notificationIds = systemNotificationRepository.selectVisibleIds(
                    userId, isRead, CommonConstant.MAX_BATCH_OPERATION_SIZE
            );
            if (CollUtil.isEmpty(notificationIds)) {
                return;
            }

            LocalDateTime now = LocalDateTime.now();
            List<SystemUserNotification> states = notificationIds.stream()
                    .map(notificationId -> markRead
                            ? newState(notificationId, userId, now, null)
                            : newState(notificationId, userId, null, now))
                    .toList();
            if (markRead) {
                systemUserNotificationRepository.upsertReadStates(states);
            } else {
                systemUserNotificationRepository.upsertRemovedStates(states);
            }
            if (notificationIds.size() < CommonConstant.MAX_BATCH_OPERATION_SIZE) {
                return;
            }
        }
    }

    private SystemUserNotification newState(Long notificationId, Long userId,
                                                LocalDateTime readTime, LocalDateTime removedTime) {
        return SystemUserNotification.builder()
                .id(IdUtil.getSnowflakeNextId())
                .notificationId(notificationId)
                .userId(userId)
                .readTime(readTime)
                .removedTime(removedTime)
                .build();
    }

    private void normalizeItem(NotificationItemVO item) {
        item.setIsRead(Boolean.TRUE.equals(item.getIsRead()));
    }

    private int normalizeListLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_LIST_LIMIT;
        }
        return Math.min(limit, MAX_LIST_LIMIT);
    }
}
