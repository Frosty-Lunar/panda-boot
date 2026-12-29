package com.panda.file.application.service;

import com.panda.file.domain.dto.filecenter.FileCenterListObjectsDTO;
import com.panda.file.domain.dto.filecenter.FileCenterObjectRequestDTO;
import com.panda.file.domain.vo.filecenter.FileCenterObjectListVO;
import com.panda.file.domain.vo.filecenter.FileCenterStorageVO;
import com.panda.file.application.storage.FileCenterStreamResource;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

public interface FileCenterService {
    List<FileCenterStorageVO> listStorages();

    FileCenterObjectListVO listObjects(FileCenterListObjectsDTO dto);

    FileCenterStreamResource preparePreview(FileCenterObjectRequestDTO dto);

    FileCenterStreamResource prepareDownload(FileCenterObjectRequestDTO dto);

    void streamObject(FileCenterStreamResource resource, OutputStream outputStream) throws IOException;
}
