package com.panda.system.interfaces.websocket.push;

import java.util.Arrays;
import java.util.Optional;

public enum MonitorTopic {
    SYSTEM("system", "monitor:system:query"),
    CACHE("cache", "monitor:cache:stats");

    private final String wireName;
    private final String permission;

    MonitorTopic(String wireName, String permission) {
        this.wireName = wireName;
        this.permission = permission;
    }

    public String wireName() {
        return this.wireName;
    }

    public String permission() {
        return this.permission;
    }

    public static Optional<MonitorTopic> fromWireName(String value) {
        return Arrays.stream(values()).filter((topic) -> topic.wireName.equalsIgnoreCase(value)).findFirst();
    }
}
