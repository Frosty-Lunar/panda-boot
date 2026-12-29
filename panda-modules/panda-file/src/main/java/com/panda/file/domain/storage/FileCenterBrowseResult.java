package com.panda.file.domain.storage;

import java.util.List;

public record FileCenterBrowseResult(List<StorageDirectory> directories, List<StorageObject> objects,
                                     String nextContinuationToken, boolean truncated) {
}