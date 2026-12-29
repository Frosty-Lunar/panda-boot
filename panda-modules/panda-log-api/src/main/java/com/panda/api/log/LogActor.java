package com.panda.api.log;

/** Actor and correlation information captured before crossing an asynchronous boundary. */
public record LogActor(Long userId, String username, String realName, String traceId) {
    public static final LogActor SYSTEM = new LogActor(null, null, null, null);
}
