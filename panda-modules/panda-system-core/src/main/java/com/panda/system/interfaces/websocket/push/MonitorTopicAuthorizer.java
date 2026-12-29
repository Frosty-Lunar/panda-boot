package com.panda.system.interfaces.websocket.push;

import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import org.springframework.stereotype.Component;

@Component
public class MonitorTopicAuthorizer {
    public Access checkTopic(SystemSessionManager.SessionIdentity identity, MonitorTopic topic) {
        if (identity == null) {
            return Access.TOKEN_INVALID;
        }
        try {
            return StpSystem.getStpLogic().hasPermission(identity.userId(), topic.permission())
                    ? Access.ALLOWED : Access.PERMISSION_DENIED;
        } catch (Exception e) {
            return Access.TOKEN_INVALID;
        }
    }

    public enum Access {
        ALLOWED,
        PERMISSION_DENIED,
        TOKEN_INVALID
    }
}
