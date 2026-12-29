package com.panda.file.application.service;

import com.panda.file.domain.vo.oss.OssHealthCheckVO;

import java.util.List;

public interface ObjectStorageHealthService {

    OssHealthCheckVO checkOne(Long id);

    List<OssHealthCheckVO> checkAllEnabled();
}
