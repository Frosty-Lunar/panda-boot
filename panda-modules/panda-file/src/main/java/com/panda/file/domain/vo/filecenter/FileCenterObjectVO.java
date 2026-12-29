package com.panda.file.domain.vo.filecenter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCenterObjectVO {
    private String key;
    private String name;
    private String extension;
    private Long size;
    private Instant lastModified;
    private String etag;
    private String storageClass;
    private FileCenterPreviewCategory previewCategory;
    private Boolean previewable;
    private String previewDisabledReason;
}
