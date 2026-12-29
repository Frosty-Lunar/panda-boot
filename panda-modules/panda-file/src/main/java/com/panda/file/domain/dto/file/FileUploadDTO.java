package com.panda.file.domain.dto.file;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传DTO
 *
 * @author Panda
 * @since 2025-09-14
 */
@Data
@Schema(description = "文件上传DTO")
public class FileUploadDTO {

    @Schema(description = "上传文件", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "上传文件不能为空")
    private MultipartFile file;

    @Schema(description = "文件目录", example = "avatar")
    private String directory = "default";
}
