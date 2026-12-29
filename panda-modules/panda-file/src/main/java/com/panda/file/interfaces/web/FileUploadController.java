package com.panda.file.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.common.result.CommonResult;
import com.panda.file.domain.dto.file.FileUploadDTO;
import com.panda.file.domain.vo.file.FileUploadVO;
import com.panda.security.auth.StpSystem;
import com.panda.file.application.service.FileUploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传控制器
 *
 * @author Panda
 * @since 2025-09-14
 */
@Tag(name = "文件上传", description = "文件上传相关接口")
@RestController
@RequestMapping("/system/file")
@RequiredArgsConstructor
@Validated
public class FileUploadController {

    private final FileUploadService fileUploadService;

    @Operation(summary = "上传文件", description = "上传文件到全局唯一活动存储")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_FILE_UPLOAD)
    @ApiLog(value = "上传文件", sensitiveFields = {"file"})
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CommonResult<FileUploadVO> uploadFile(
            @Parameter(description = "上传的文件", required = true)
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "文件目录", example = "avatar")
            @RequestParam(value = "directory", defaultValue = "default")
            @Pattern(regexp = "avatar|notification|default", message = "不支持的上传目录") String directory) {

        FileUploadDTO fileUploadDTO = new FileUploadDTO();
        fileUploadDTO.setFile(file);
        fileUploadDTO.setDirectory(directory);
        return CommonResult.data(fileUploadService.uploadFile(fileUploadDTO));
    }


}
