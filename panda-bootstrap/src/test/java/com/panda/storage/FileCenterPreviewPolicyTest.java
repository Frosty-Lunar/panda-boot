package com.panda.storage;

import com.panda.file.application.storage.FileCenterPreviewPolicy;
import com.panda.file.domain.vo.filecenter.FileCenterPreviewCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileCenterPreviewPolicyTest {

    @Test
    void allowsSafeWhitelistedTypesWithinCategoryLimit() {
        var image = FileCenterPreviewPolicy.classify("路径/图片.webp", "image/webp", 1024L);
        var text = FileCenterPreviewPolicy.classify("source.json", "application/json; charset=utf-8", 1024L);
        var office = FileCenterPreviewPolicy.classify("report.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", 1024L);

        assertEquals(FileCenterPreviewCategory.IMAGE, image.category());
        assertTrue(image.previewable());
        assertEquals(FileCenterPreviewCategory.TEXT, text.category());
        assertTrue(text.previewable());
        assertEquals(FileCenterPreviewCategory.WORD, office.category());
        assertTrue(office.previewable());

        var audioOgg = FileCenterPreviewPolicy.classify("voice.ogg", "audio/ogg", 1024L);
        var videoOgg = FileCenterPreviewPolicy.classify("clip.ogg", "video/ogg", 1024L);
        assertEquals(FileCenterPreviewCategory.AUDIO, audioOgg.category());
        assertTrue(audioOgg.previewable());
        assertEquals(FileCenterPreviewCategory.VIDEO, videoOgg.category());
        assertTrue(videoOgg.previewable());
    }

    @Test
    void rejectsDangerousMismatchedUnknownMacroAndOversizedTypes() {
        assertFalse(FileCenterPreviewPolicy.classify("x.svg", "image/svg+xml", 10L).previewable());
        assertFalse(FileCenterPreviewPolicy.classify("x.png", "text/html", 10L).previewable());
        assertFalse(FileCenterPreviewPolicy.classify("x.png", "application/pdf", 10L).previewable());
        assertFalse(FileCenterPreviewPolicy.classify("x.exe", "application/octet-stream", 10L).previewable());
        assertFalse(FileCenterPreviewPolicy.classify("x.docm", "application/octet-stream", 10L).previewable());
        assertFalse(FileCenterPreviewPolicy.classify("x.txt", "text/plain", 2L * 1024 * 1024 + 1).previewable());
    }
}
