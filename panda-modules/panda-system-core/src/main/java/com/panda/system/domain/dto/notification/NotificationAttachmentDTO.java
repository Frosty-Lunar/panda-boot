package com.panda.system.domain.dto.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通知附件项
 *
 * @author panda
 */
@Schema(description = "通知附件项")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class NotificationAttachmentDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "文件名", requiredMode = Schema.RequiredMode.REQUIRED, example = "升级说明.pdf")
    @NotBlank(message = "附件名称不能为空")
    @Size(max = 200, message = "附件名称长度不能超过200个字符")
    private String name;

    @Schema(description = "下载地址（内部路由或 HTTP(S) 地址）", requiredMode = Schema.RequiredMode.REQUIRED, example = "/api/system/file/1/download")
    @NotBlank(message = "附件地址不能为空")
    @Size(max = 500, message = "附件地址长度不能超过500个字符")
    private String url;

    @Schema(description = "文件大小（字节）", example = "10240")
    @Min(value = 0, message = "附件大小不能为负数")
    private Long size;
}
