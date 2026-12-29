package com.panda.file.domain.vo.file;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文件上传结果VO
 *
 * @author Panda
 * @since 2025-09-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文件上传结果VO")
public class FileUploadVO {

    @Schema(description = "文件访问URL")
    private String url;

    @Schema(description = "文件名称")
    private String fileName;

    @Schema(description = "文件大小（字节）")
    private Long fileSize;

    @Schema(description = "文件类型")
    private String contentType;

    @Schema(description = "上传时间戳")
    private Long uploadTime;

    @Schema(description = "本次上传使用的存储配置 ID")
    private Long storageConfigId;

    @Schema(description = "本次上传使用的存储配置名称")
    private String storageConfigName;

    @Schema(description = "本次上传使用的存储类型")
    private String storageType;

    @Schema(description = "对象存储 Object Key")
    private String objectKey;
}
