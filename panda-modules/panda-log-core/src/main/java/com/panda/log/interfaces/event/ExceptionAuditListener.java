package com.panda.log.interfaces.event;

import com.panda.framework.web.RequestExceptionEvent;
import com.panda.log.application.capture.LogAuditRecorder;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 将通用 Web 异常事件接入审计采集流水线。 */
@Component
public class ExceptionAuditListener {

    private final LogAuditRecorder recorder;

    public ExceptionAuditListener(LogAuditRecorder recorder) {
        this.recorder = recorder;
    }

    @EventListener
    public void onRequestException(RequestExceptionEvent event) {
        recorder.exception(event.failure());
    }
}
