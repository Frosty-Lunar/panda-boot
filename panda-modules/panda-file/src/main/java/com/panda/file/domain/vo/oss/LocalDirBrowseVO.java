package com.panda.file.domain.vo.oss;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 服务器目录浏览 VO(本地存储根目录选择)。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "服务器目录浏览 VO")
public class LocalDirBrowseVO {

    @Schema(description = "当前目录的规范化绝对路径;根驱动器列表时为 null")
    private String path;

    @Schema(description = "上一级目录;已到根时为 null")
    private String parent;

    @Schema(description = "当前目录下的子目录")
    private List<DirEntry> directories;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Schema(description = "子目录项")
    public static class DirEntry {

        @Schema(description = "目录名")
        private String name;

        @Schema(description = "目录完整路径,用于继续下钻")
        private String path;
    }
}
