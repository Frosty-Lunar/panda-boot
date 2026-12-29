package com.panda.file.domain.vo.filecenter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCenterObjectListVO {
    private Long storageId;
    private String root;
    private String directory;
    private List<FileCenterDirectoryVO> directories;
    private List<FileCenterObjectVO> objects;
    private String nextContinuationToken;
    private Boolean truncated;
}
