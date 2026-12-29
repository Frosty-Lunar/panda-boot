package com.panda.file.interfaces.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.api.log.ApiLog;
import com.panda.common.constant.PermissionConstants;
import com.panda.common.result.CommonResult;
import com.panda.file.domain.dto.filecenter.FileCenterListObjectsDTO;
import com.panda.file.domain.dto.filecenter.FileCenterObjectRequestDTO;
import com.panda.file.domain.vo.filecenter.FileCenterObjectListVO;
import com.panda.file.domain.vo.filecenter.FileCenterStorageVO;
import com.panda.security.auth.StpSystem;
import com.panda.file.application.service.FileCenterService;
import com.panda.file.application.storage.FileCenterStreamResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "管理后台 - 文件中心")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/system/file-center")
public class FileCenterController {

    private final FileCenterService fileCenterService;

    @GetMapping("/storages")
    @Operation(operationId = "fileCenterStorages", summary = "获取文件中心存储列表")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_FILE_CENTER_QUERY)
    @ApiLog(value = "查询文件中心存储列表", recordResponseBody = false)
    public CommonResult<List<FileCenterStorageVO>> listStorages() {
        return CommonResult.data(fileCenterService.listStorages());
    }

    @PostMapping("/objects/list")
    @Operation(operationId = "fileCenterObjects", summary = "浏览存储文件对象")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_FILE_CENTER_QUERY)
    @ApiLog(value = "查询文件中心对象列表", recordResponseBody = false)
    public CommonResult<FileCenterObjectListVO> listObjects(@Valid @RequestBody FileCenterListObjectsDTO dto) {
        return CommonResult.data(fileCenterService.listObjects(dto));
    }

    @PostMapping("/objects/preview")
    @Operation(operationId = "fileCenterPreview", summary = "预览存储文件对象")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_FILE_CENTER_PREVIEW)
    @ApiLog(value = "预览文件中心对象", recordResponseBody = false)
    public ResponseEntity<StreamingResponseBody> preview(@Valid @RequestBody FileCenterObjectRequestDTO dto) {
        return streamingResponse(fileCenterService.preparePreview(dto), false);
    }

    @PostMapping("/objects/download")
    @Operation(operationId = "fileCenterDownload", summary = "下载存储文件对象")
    @SaCheckPermission(type = StpSystem.LOGIN_TYPE, value = PermissionConstants.SYSTEM_FILE_CENTER_DOWNLOAD)
    @ApiLog(value = "下载文件中心对象", recordResponseBody = false)
    public ResponseEntity<StreamingResponseBody> download(@Valid @RequestBody FileCenterObjectRequestDTO dto) {
        return streamingResponse(fileCenterService.prepareDownload(dto), true);
    }

    private ResponseEntity<StreamingResponseBody> streamingResponse(FileCenterStreamResource resource,
                                                                     boolean attachment) {
        ContentDisposition disposition = (attachment ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(resource.fileName(), StandardCharsets.UTF_8)
                .build();
        StreamingResponseBody responseBody = outputStream -> fileCenterService.streamObject(resource, outputStream);
        return ResponseEntity.ok()
                .contentType(safeMediaType(resource.contentType()))
                .contentLength(resource.contentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(responseBody);
    }

    private MediaType safeMediaType(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (IllegalArgumentException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
