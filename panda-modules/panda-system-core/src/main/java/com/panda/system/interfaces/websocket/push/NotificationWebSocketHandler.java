package com.panda.system.interfaces.websocket.push;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.security.auth.SystemSessionManager;
import com.panda.system.application.service.SystemNotificationService;
import com.panda.system.application.service.UserNotificationService;
import com.panda.websocket.AuthenticatedWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class NotificationWebSocketHandler extends AuthenticatedWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketHandler.class);

    private final ExecutorService pushExecutor = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("ws-notification-push-", 0L).factory());
    private final SystemNotificationService systemNotificationService;
    private final UserNotificationService userNotificationService;

    public NotificationWebSocketHandler(@Lazy SystemNotificationService systemNotificationService,
                                        @Lazy UserNotificationService userNotificationService,
                                        SystemSessionManager sessionManager) {
        super("ws-notification-auth-", sessionManager);
        this.systemNotificationService = systemNotificationService;
        this.userNotificationService = userNotificationService;
    }

    @Override
    protected String endpointName() {
        return "通知";
    }

    @Override
    protected void authenticate(WebSocketSession session, String payload) {
        JSONObject authMessage;
        try {
            authMessage = JSONUtil.parseObj(payload);
        } catch (Exception e) {
            this.rejectUnauthenticated(session, "认证消息格式非法");
            return;
        }
        if (!StrUtil.equals("AUTH", authMessage.getStr("type"))) {
            this.rejectUnauthenticated(session, "首帧不是认证消息");
            return;
        }
        String token = StrUtil.trimToNull(authMessage.getStr("token"));
        if (token == null) {
            this.rejectUnauthenticated(session, "认证失败");
            return;
        }
        SystemSessionManager.SessionIdentity identity = this.registerAuthenticatedSession(session, token);
        if (identity == null) {
            return;
        }
        this.sendMessage(session, new TextMessage(JSONUtil.createObj().set("type", "AUTHENTICATED").toString()));
        if (this.validateAuthenticatedSession(session.getId())) {
            this.sendUnreadCount(session, identity);
        }
    }

    @Override
    protected void handleAuthenticatedMessage(WebSocketSession session, String payload) {
    }

    @Override
    protected void onSessionCleanup(String sessionId) {
    }

    @Override
    protected void onShutdown() {
        this.pushExecutor.close();
    }

    public void pushNotification(SystemNotification notification) {
        if (notification != null && !this.authenticatedSessionIds().isEmpty()) {
            this.pushExecutor.execute(() -> this.deliverNotification(notification));
        }
    }

    void deliverNotification(SystemNotification notification) {
        for (String sessionId : this.authenticatedSessionIds()) {
            WebSocketSession session = this.sessionById(sessionId);
            if (session == null || !this.validateAuthenticatedSession(sessionId)) {
                continue;
            }
            SystemSessionManager.SessionIdentity identity = this.identityForSession(sessionId);
            if (identity == null) {
                continue;
            }
            try {
                if (this.systemNotificationService.isVisibleTo(notification, identity.userId())) {
                    this.sendMessage(session, new TextMessage(JSONUtil.createObj()
                            .set("type", "NEW_NOTIFICATION")
                            .set("notification", this.buildNotificationPayload(notification))
                            .toString()));
                }
            } catch (Exception e) {
                this.closeInvalidAuthenticatedSession(session);
                log.warn("推送通知失败，已清理会话 sessionId={}, notificationId={}",
                        sessionId, notification.getId(), e);
            }
        }
    }

    private void sendUnreadCount(WebSocketSession session, SystemSessionManager.SessionIdentity identity) {
        this.sendMessage(session, new TextMessage(JSONUtil.createObj()
                .set("type", "UNREAD_COUNT")
                .set("count", this.userNotificationService.countMyUnread(identity.userId()))
                .toString()));
    }

    private JSONObject buildNotificationPayload(SystemNotification notification) {
        return JSONUtil.createObj()
                .set("id", notification.getId())
                .set("title", notification.getTitle())
                .set("message", notification.getContent())
                .set("priority", notification.getPriority())
                .set("link", notification.getLink())
                .set("deliverChannels", notification.getDeliverChannels())
                .set("date", notification.getCreateTime());
    }
}
