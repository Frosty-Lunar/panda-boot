package com.panda.system.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import com.panda.common.entity.PageResult;
import com.panda.common.result.CommonResult;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.dto.notification.PageMyNotificationDTO;
import com.panda.system.domain.vo.notification.FindSystemNotificationVO;
import com.panda.system.domain.vo.notification.QuerySystemNotificationVO;
import com.panda.system.domain.vo.role.GetAllSystemRoleVO;
import com.panda.system.domain.vo.notification.MyNotificationStatsVO;
import com.panda.system.domain.vo.notification.NotificationItemVO;
import com.panda.system.domain.vo.notification.NotificationReceiptStatsVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemNotificationService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.UserNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理后台 - 通知管理
 *
 * @author panda
 */
@Tag(name = "管理后台 - 通知管理")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/system/notification")
public class SystemNotificationController {

    private final SystemNotificationService systemNotificationService;
    private final UserNotificationService userNotificationService;
    private final SystemRoleService systemRoleService;

    @PostMapping("/page")
    @Operation(operationId = "1", summary = "获得通知分页列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:querySystemNotification")
    @ApiLog(value = "查询通知列表", recordResponseBody = false)
    public CommonResult<PageResult<QuerySystemNotificationVO>> pageNotifications(@Validated @RequestBody QuerySystemNotificationDTO dto) {
        return CommonResult.data(systemNotificationService.pageNotifications(dto));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "2", summary = "获取通知详情")
    @Parameter(name = "id", description = "通知ID", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:findSystemNotification")
    @ApiLog("获取通知详情")
    public CommonResult<FindSystemNotificationVO> getNotification(@PathVariable @Positive Long id) {
        return CommonResult.data(systemNotificationService.getNotification(id));
    }

    @GetMapping("/{id}/receipt-stats")
    @Operation(operationId = "notificationReceiptStats", summary = "获取通知回执统计")
    @Parameter(name = "id", description = "通知ID", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:querySystemNotification")
    @ApiLog(value = "查询通知回执统计", recordResponseBody = false)
    public CommonResult<NotificationReceiptStatsVO> getReceiptStats(@PathVariable @Positive Long id) {
        return CommonResult.data(systemNotificationService.getReceiptStats(id));
    }

    @PostMapping
    @Operation(operationId = "3", summary = "创建通知")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:addSystemNotification")
    @ApiLog("创建通知")
    public CommonResult<Boolean> createNotification(@Validated @RequestBody AddSystemNotificationDTO dto) {
        return CommonResult.data(systemNotificationService.createNotification(dto));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "4", summary = "修改通知")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:updateSystemNotification")
    @ApiLog("修改通知")
    public CommonResult<Boolean> updateNotification(@PathVariable @Positive Long id,
                                                    @Validated @RequestBody UpdateSystemNotificationDTO dto) {
        return CommonResult.data(systemNotificationService.updateNotification(id, dto));
    }

    @PutMapping("/{id}/status")
    @Operation(operationId = "updateNotificationStatus", summary = "更新通知状态")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:updateSystemNotification")
    @ApiLog("更新通知状态")
    public CommonResult<Boolean> updateNotificationStatus(@PathVariable @Positive Long id,
                                                          @RequestParam @Min(value = 1, message = "通知状态最小值为1") @Max(value = 2, message = "通知状态最大值为2") Integer status) {
        return CommonResult.data(systemNotificationService.updateNotificationStatus(id, status));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "5", summary = "删除通知")
    @Parameter(name = "id", description = "通知ID", required = true, example = "1024")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:deleteSystemNotification")
    @ApiLog("删除通知")
    public CommonResult<Boolean> deleteNotification(@PathVariable @Positive Long id) {
        return CommonResult.data(systemNotificationService.deleteNotification(id));
    }

    @GetMapping("/target-roles")
    @Operation(operationId = "notificationTargetRoles", summary = "查询通知可选后台角色")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = "system:notification:querySystemNotification")
    @ApiLog(value = "查询通知可选角色", recordResponseBody = false)
    public CommonResult<List<GetAllSystemRoleVO>> listTargetRoles() {
        return CommonResult.data(systemRoleService.getAllSystemRole());
    }

    // ==================== 管理端 - 我的通知 ====================

    @GetMapping("/my/list")
    @Operation(operationId = "myNotificationList", summary = "获取当前管理员通知列表")
    @ApiLog(value = "获取管理员通知列表", recordResponseBody = false)
    public CommonResult<List<NotificationItemVO>> listNotifications(
            @RequestParam(defaultValue = "false") boolean onlyUnread,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int limit) {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(userNotificationService.listMyNotifications(userId, onlyUnread, limit));
    }

    @PostMapping("/my/page")
    @Operation(operationId = "myNotificationPage", summary = "分页获取当前管理员通知列表")
    @ApiLog(value = "分页获取管理员通知", recordResponseBody = false)
    public CommonResult<PageResult<NotificationItemVO>> pageMyNotifications(@Validated @RequestBody PageMyNotificationDTO dto) {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(userNotificationService.pageMyNotifications(userId, dto));
    }

    @GetMapping("/my/unread-count")
    @Operation(operationId = "myNotificationUnreadCount", summary = "获取未读通知数量")
    @ApiLog(value = "获取管理员未读数量", recordResponseBody = false)
    public CommonResult<Long> unreadCount() {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(userNotificationService.countMyUnread(userId));
    }

    @GetMapping("/my/popups")
    @Operation(operationId = "myNotificationPopups", summary = "获取登录弹窗公告列表")
    @ApiLog(value = "获取登录弹窗公告", recordResponseBody = false)
    public CommonResult<List<NotificationItemVO>> listPopupNotifications(
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(systemNotificationService.listMyPopups(userId, limit));
    }

    @GetMapping("/my/pinned")
    @Operation(operationId = "myNotificationPinned", summary = "获取置顶公告列表")
    @ApiLog(value = "获取置顶公告", recordResponseBody = false)
    public CommonResult<List<NotificationItemVO>> listPinnedNotifications(
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(systemNotificationService.listMyPinned(userId, limit));
    }

    @GetMapping("/my/banners")
    @Operation(operationId = "myNotificationBanners", summary = "获取顶部横幅公告列表")
    @ApiLog(value = "获取顶部横幅公告", recordResponseBody = false)
    public CommonResult<List<NotificationItemVO>> listBannerNotifications(
            @RequestParam(defaultValue = "5") @Min(1) @Max(10) int limit) {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(systemNotificationService.listMyBanners(userId, limit));
    }

    @GetMapping("/my/stats")
    @Operation(operationId = "myNotificationStats", summary = "获取通知统计（未读总数+各类型未读计数）")
    @ApiLog(value = "获取管理员通知统计", recordResponseBody = false)
    public CommonResult<MyNotificationStatsVO> myStats() {
        Long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(userNotificationService.getMyStats(userId));
    }

    @PostMapping("/my/{id}/read")
    @Operation(operationId = "myNotificationRead", summary = "标记单条通知已读")
    @Parameter(name = "id", description = "通知ID", required = true)
    @ApiLog("管理员标记通知已读")
    public CommonResult<Void> markAsRead(@PathVariable @Positive Long id) {
        Long userId = StpSystem.getLoginIdAsLong();
        userNotificationService.markAsRead(userId, id);
        return CommonResult.success();
    }

    @PostMapping("/my/{id}/receipt")
    @Operation(operationId = "myNotificationReceipt", summary = "确认必读公告回执")
    @Parameter(name = "id", description = "通知ID", required = true)
    @ApiLog("管理员确认通知回执")
    public CommonResult<Void> acknowledgeReceipt(@PathVariable @Positive Long id) {
        Long userId = StpSystem.getLoginIdAsLong();
        userNotificationService.acknowledgeReceipt(userId, id);
        return CommonResult.success();
    }

    @PostMapping("/my/read-all")
    @Operation(operationId = "myNotificationReadAll", summary = "标记所有通知已读")
    @ApiLog("管理员标记全部已读")
    public CommonResult<Void> markAllAsRead() {
        Long userId = StpSystem.getLoginIdAsLong();
        userNotificationService.markAllAsRead(userId);
        return CommonResult.success();
    }

    @PostMapping("/my/{id}/remove")
    @Operation(operationId = "myNotificationRemove", summary = "删除单条通知")
    @Parameter(name = "id", description = "通知ID", required = true)
    @ApiLog("管理员删除通知")
    public CommonResult<Void> removeNotification(@PathVariable @Positive Long id) {
        Long userId = StpSystem.getLoginIdAsLong();
        userNotificationService.removeNotification(userId, id);
        return CommonResult.success();
    }

    @PostMapping("/my/clear")
    @Operation(operationId = "myNotificationClear", summary = "清空所有通知")
    @ApiLog("管理员清空通知")
    public CommonResult<Void> clearAll() {
        Long userId = StpSystem.getLoginIdAsLong();
        userNotificationService.clearAll(userId);
        return CommonResult.success();
    }
}
