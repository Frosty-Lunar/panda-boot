package com.panda.file.application.service;

import com.panda.file.domain.dto.file.FileUploadDTO;
import com.panda.file.domain.vo.file.FileUploadVO;

/**
 * 文件上传服务接口
 *
 * @author Panda
 * @since 2025-09-14
 */
public interface FileUploadService {

    /**
     * 上传文件到对象存储
     *
     * @param fileUploadDTO 文件上传DTO
     * @return 文件上传结果
     */
    FileUploadVO uploadFile(FileUploadDTO fileUploadDTO);

}
