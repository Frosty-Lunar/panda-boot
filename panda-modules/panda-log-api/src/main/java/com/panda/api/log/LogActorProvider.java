package com.panda.api.log;

/** Authentication modules adapt their own identity model without coupling collectors to that model. */
@FunctionalInterface
public interface LogActorProvider {
    LogActor currentActor();
}
