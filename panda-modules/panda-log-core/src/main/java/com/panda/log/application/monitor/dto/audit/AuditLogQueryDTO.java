package com.panda.log.application.monitor.dto.audit;

import com.panda.api.log.LogType;
import com.panda.common.entity.PageParam;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class AuditLogQueryDTO extends PageParam {
    private LogType type;
    @Size(max = 128)
    private String businessType;
    @Size(max = 128)
    private String businessId;
    @Size(max = 64)
    private String traceId;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @AssertTrue(message = "审计类型仅支持 OPERATION、EXCEPTION 或 DATA_CHANGE")
    public boolean isAuditType() {
        return type != LogType.API && type != LogType.LOGIN;
    }

    @AssertTrue(message = "开始时间不能晚于结束时间")
    public boolean isTimeRangeValid() {
        return startTime == null || endTime == null || !startTime.isAfter(endTime);
    }
}
