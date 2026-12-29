package com.panda.file.domain.vo.filecenter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileCenterDirectoryVO {
    private String name;
    private String prefix;
}
