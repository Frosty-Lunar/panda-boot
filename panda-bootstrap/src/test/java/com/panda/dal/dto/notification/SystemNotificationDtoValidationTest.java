package com.panda.dal.dto.notification;

import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.dto.notification.QuerySystemNotificationDTO;
import com.panda.system.domain.dto.notification.NotificationTargetRuleDTO;
import com.panda.system.domain.dto.notification.NotificationAttachmentDTO;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.common.constant.CommonConstant;
import com.panda.common.util.ValidationUtils;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 通知 DTO 校验契约：状态生命周期（0~4）、展示渠道、阅读要求、规则段与附件上限。
 */
class SystemNotificationDtoValidationTest {

    @Test
    void addAcceptsDraftPublishedAndScheduledStatuses() {
        for (int status : new int[]{0, 1, 3}) {
            AddSystemNotificationDTO dto = validAdd();
            dto.setStatus(status);
            assertDoesNotThrow(() -> ValidationUtils.validate(dto));
        }
    }

    @Test
    void addRejectsExpiredOrNegativeStatus() {
        AddSystemNotificationDTO expired = validAdd();
        expired.setStatus(4);
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(expired));

        AddSystemNotificationDTO negative = validAdd();
        negative.setStatus(-1);
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(negative));
    }

    @Test
    void addRejectsMissingRequiredFields() {
        AddSystemNotificationDTO blankTitle = validAdd();
        blankTitle.setTitle("   ");
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(blankTitle));

        AddSystemNotificationDTO nullContent = validAdd();
        nullContent.setContent(null);
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(nullContent));

        AddSystemNotificationDTO blankPriority = validAdd();
        blankPriority.setPriority("");
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(blankPriority));
    }

    @Test
    void deliverChannelsAreLimitedToOneEntryPerDeliverySurface() {
        AddSystemNotificationDTO allFour = validAdd();
        allFour.setDeliverChannels(List.of("BOARD", "POPUP", "BANNER", "PINNED"));
        assertDoesNotThrow(() -> ValidationUtils.validate(allFour));

        AddSystemNotificationDTO duplicated = validAdd();
        duplicated.setDeliverChannels(List.of("BOARD", "POPUP", "BANNER", "PINNED", "BOARD"));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(duplicated));
    }

    @Test
    void readRequiredOnlyAllowsNoneReadAndReceipt() {
        for (int value : new int[]{0, 1, 2}) {
            AddSystemNotificationDTO dto = validAdd();
            dto.setReadRequired(value);
            assertDoesNotThrow(() -> ValidationUtils.validate(dto));
        }
        AddSystemNotificationDTO invalid = validAdd();
        invalid.setReadRequired(3);
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(invalid));
    }

    @Test
    void targetIdsMustBePositiveAndRespectTheBatchLimit() {
        AddSystemNotificationDTO nonPositive = validAdd();
        nonPositive.setTargetIds(List.of(0L));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(nonPositive));

        AddSystemNotificationDTO excessive = validAdd();
        excessive.setTargetIds(IntStream.rangeClosed(1, CommonConstant.MAX_BATCH_OPERATION_SIZE + 1)
                .mapToObj(Long::valueOf)
                .toList());
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(excessive));
    }

    @Test
    void targetRuleSegmentsAreBounded() {
        AddSystemNotificationDTO excessive = validAdd();
        excessive.setTargetRules(IntStream.rangeClosed(1, 21)
                .mapToObj(index -> NotificationTargetRuleDTO.builder()
                        .mode("INCLUDE")
                        .targetType("USER")
                        .ids(List.of((long) index))
                        .build())
                .toList());
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(excessive));
    }

    @Test
    void attachmentsAreBoundedAndRequireNameAndUrl() {
        AddSystemNotificationDTO excessive = validAdd();
        excessive.setAttachments(IntStream.rangeClosed(1, 11)
                .mapToObj(index -> NotificationAttachmentDTO.builder()
                        .name("file-" + index)
                        .url("/system/file/" + index + "/download")
                        .build())
                .toList());
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(excessive));

        AddSystemNotificationDTO blankUrl = validAdd();
        blankUrl.setAttachments(List.of(NotificationAttachmentDTO.builder()
                .name("升级说明.pdf")
                .url("   ")
                .build()));
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(blankUrl));
    }

    @Test
    void updateRequiresStatusAndRejectsSystemOnlyExpiredStatus() {
        UpdateSystemNotificationDTO missingStatus = validUpdate();
        missingStatus.setStatus(null);
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(missingStatus));

        UpdateSystemNotificationDTO expired = validUpdate();
        expired.setStatus(4);
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(expired));

        for (int status : new int[]{0, 1, 2, 3}) {
            UpdateSystemNotificationDTO dto = validUpdate();
            dto.setStatus(status);
            assertDoesNotThrow(() -> ValidationUtils.validate(dto));
        }
    }

    @Test
    void queryAcceptsEveryStoredStatusIncludingExpired() {
        for (int status : new int[]{0, 1, 2, 3, 4}) {
            QuerySystemNotificationDTO dto = QuerySystemNotificationDTO.builder().status(status).build();
            assertDoesNotThrow(() -> ValidationUtils.validate(dto));
        }
        QuerySystemNotificationDTO outOfRange = QuerySystemNotificationDTO.builder().status(5).build();
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(outOfRange));
    }

    @Test
    void queryRejectsReversedCreateTimeRange() {
        QuerySystemNotificationDTO reversed = QuerySystemNotificationDTO.builder()
                .startCreateTime(LocalDateTime.of(2026, 8, 2, 12, 0))
                .endCreateTime(LocalDateTime.of(2026, 8, 2, 11, 59))
                .build();
        assertThrows(ConstraintViolationException.class, () -> ValidationUtils.validate(reversed));

        QuerySystemNotificationDTO ordered = QuerySystemNotificationDTO.builder()
                .startCreateTime(LocalDateTime.of(2026, 8, 1, 0, 0))
                .endCreateTime(LocalDateTime.of(2026, 8, 2, 23, 59))
                .build();
        assertDoesNotThrow(() -> ValidationUtils.validate(ordered));
    }

    private static AddSystemNotificationDTO validAdd() {
        AddSystemNotificationDTO dto = new AddSystemNotificationDTO();
        dto.setTitle("系统升级公告");
        dto.setContent("今晚 22:00 起滚动发布");
        dto.setPriority("NORMAL");
        dto.setTargetRules(List.of(NotificationTargetRuleDTO.builder()
                .mode("INCLUDE")
                .targetType("ALL")
                .ids(List.of())
                .build()));
        return dto;
    }

    private static UpdateSystemNotificationDTO validUpdate() {
        UpdateSystemNotificationDTO dto = new UpdateSystemNotificationDTO();
        dto.setTitle("系统升级公告");
        dto.setContent("今晚 22:00 起滚动发布");
        dto.setPriority("NORMAL");
        dto.setTargetRules(List.of(NotificationTargetRuleDTO.builder()
                .mode("INCLUDE")
                .targetType("ALL")
                .ids(List.of())
                .build()));
        dto.setStatus(1);
        return dto;
    }
}
