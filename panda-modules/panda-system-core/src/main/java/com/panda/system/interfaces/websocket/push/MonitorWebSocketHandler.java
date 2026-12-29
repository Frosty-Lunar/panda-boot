package com.panda.system.interfaces.websocket.push;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.panda.security.auth.SystemSessionManager;
import com.panda.websocket.AuthenticatedWebSocketHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@Component
public class MonitorWebSocketHandler extends AuthenticatedWebSocketHandler {
    private static final long DEFAULT_INTERVAL_MS = 5000L;

    private final MonitorTopicPublisher topicPublisher;
    private final MonitorTopicAuthorizer topicAuthorizer;

    public MonitorWebSocketHandler(MonitorTopicPublisher topicPublisher, MonitorTopicAuthorizer topicAuthorizer,
                                   SystemSessionManager sessionManager) {
        super("ws-monitor-auth-", sessionManager);
        this.topicPublisher = topicPublisher;
        this.topicAuthorizer = topicAuthorizer;
    }

    @Override
    protected String endpointName() {
        return "监控";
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
        if (this.registerAuthenticatedSession(session, token) != null) {
            this.sendJson(session, JSONUtil.createObj().set("type", "AUTHENTICATED"));
        }
    }

    @Override
    protected void handleAuthenticatedMessage(WebSocketSession session, String payload) {
        SystemSessionManager.SessionIdentity context = this.identityForSession(session.getId());
        if (context != null) {
            this.handleCommand(session, context, payload);
        }
    }

    @Override
    protected void onSessionCleanup(String sessionId) {
        this.topicPublisher.unsubscribeAll(sessionId);
    }

    @Override
    protected void onShutdown() {
    }

    private void handleCommand(WebSocketSession session, SystemSessionManager.SessionIdentity context,
                               String payload) {
        JSONObject command;
        try {
            command = JSONUtil.parseObj(payload);
        } catch (Exception e) {
            this.sendError(session, null, "INVALID_COMMAND", "监控指令格式非法");
            return;
        }
        String type = command.getStr("type");
        MonitorTopic topic = MonitorTopic.fromWireName(command.getStr("topic")).orElse(null);
        if (topic == null) {
            this.sendError(session, command.getStr("topic"), "INVALID_TOPIC", "未知监控主题");
            return;
        }
        if ("SUBSCRIBE".equals(type)) {
            this.subscribe(session, context, topic, this.clampInterval(command.getLong("interval", DEFAULT_INTERVAL_MS)));
        } else if ("UNSUBSCRIBE".equals(type)) {
            this.topicPublisher.unsubscribe(session.getId(), topic);
            this.sendJson(session, JSONUtil.createObj().set("type", "UNSUBSCRIBED").set("topic", topic.wireName()));
        } else if ("SET_INTERVAL".equals(type)) {
            this.setInterval(session, context, topic, this.clampInterval(command.getLong("interval", DEFAULT_INTERVAL_MS)));
        } else {
            this.sendError(session, topic.wireName(), "INVALID_COMMAND", "未知监控指令");
        }
    }

    private void subscribe(WebSocketSession session, SystemSessionManager.SessionIdentity context,
                           MonitorTopic topic, long intervalMs) {
        MonitorTopicAuthorizer.Access access = this.topicAuthorizer.checkTopic(context, topic);
        if (access == MonitorTopicAuthorizer.Access.TOKEN_INVALID) {
            this.closeInvalidAuthenticatedSession(session);
            return;
        }
        if (access == MonitorTopicAuthorizer.Access.PERMISSION_DENIED) {
            this.topicPublisher.unsubscribe(session.getId(), topic);
            this.sendError(session, topic.wireName(), "PERMISSION_DENIED", "无该监控主题权限");
            return;
        }
        this.topicPublisher.subscribe(session.getId(), topic, intervalMs,
                (snapshot) -> this.deliverSnapshot(session.getId(), snapshot));
        if (!this.validateAuthenticatedSession(session.getId())) {
            this.topicPublisher.unsubscribeAll(session.getId());
            return;
        }
        this.sendJson(session, JSONUtil.createObj().set("type", "SUBSCRIBED")
                .set("topic", topic.wireName()).set("interval", intervalMs));
    }

    private void setInterval(WebSocketSession session, SystemSessionManager.SessionIdentity context,
                             MonitorTopic topic, long intervalMs) {
        MonitorTopicAuthorizer.Access access = this.topicAuthorizer.checkTopic(context, topic);
        if (access == MonitorTopicAuthorizer.Access.TOKEN_INVALID) {
            this.closeInvalidAuthenticatedSession(session);
            return;
        }
        if (access == MonitorTopicAuthorizer.Access.PERMISSION_DENIED) {
            this.topicPublisher.unsubscribe(session.getId(), topic);
            this.sendError(session, topic.wireName(), "PERMISSION_DENIED", "无该监控主题权限");
            return;
        }
        if (!this.topicPublisher.setInterval(session.getId(), topic, intervalMs)) {
            this.sendError(session, topic.wireName(), "NOT_SUBSCRIBED", "主题尚未订阅");
            return;
        }
        this.sendJson(session, JSONUtil.createObj().set("type", "SUBSCRIBED")
                .set("topic", topic.wireName()).set("interval", intervalMs));
    }

    private void deliverSnapshot(String sessionId, MonitorTopicPublisher.MonitorTopicSnapshot snapshot) {
        WebSocketSession session = this.sessionById(sessionId);
        if (session == null || !this.validateAuthenticatedSession(sessionId)) {
            return;
        }
        SystemSessionManager.SessionIdentity context = this.identityForSession(sessionId);
        if (context == null) {
            return;
        }
        MonitorTopicAuthorizer.Access access = this.topicAuthorizer.checkTopic(context, snapshot.topic());
        if (access == MonitorTopicAuthorizer.Access.TOKEN_INVALID) {
            this.closeInvalidAuthenticatedSession(session);
            return;
        }
        if (access == MonitorTopicAuthorizer.Access.PERMISSION_DENIED) {
            this.topicPublisher.unsubscribe(sessionId, snapshot.topic());
            this.sendError(session, snapshot.topic().wireName(), "PERMISSION_DENIED", "无该监控主题权限");
            return;
        }
        this.sendJson(session, JSONUtil.createObj().set("type", "SNAPSHOT")
                .set("topic", snapshot.topic().wireName()).set("sequence", snapshot.sequence())
                .set("sampledAt", snapshot.sampledAt()).set("data", snapshot.data()));
    }

    private void sendError(WebSocketSession session, String topic, String code, String message) {
        JSONObject payload = JSONUtil.createObj().set("type", "ERROR").set("code", code).set("message", message);
        if (topic != null) {
            payload.set("topic", topic);
        }
        this.sendJson(session, payload);
    }

    private void sendJson(WebSocketSession session, JSONObject payload) {
        this.sendMessage(session, new TextMessage(payload.toString()));
    }

    private long clampInterval(long interval) {
        return Math.max(1000L, Math.min(60000L, interval));
    }
}
