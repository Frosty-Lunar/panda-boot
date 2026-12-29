package com.panda.storage;

import com.panda.file.application.storage.FileCenterContinuationTokenCodec;
import com.panda.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileCenterContinuationTokenCodecTest {

    @Test
    void roundTripsProviderTokenOnlyWithinExactStorageDirectoryAndSearchScope() {
        String encoded = FileCenterContinuationTokenCodec.encode(11L, "目录/../", "报告 %?#", "opaque+/=token");

        assertEquals("opaque+/=token",
                FileCenterContinuationTokenCodec.decode(encoded, 11L, "目录/../", "报告 %?#"));
        assertThrows(BusinessException.class,
                () -> FileCenterContinuationTokenCodec.decode(encoded, 12L, "目录/../", "报告 %?#"));
        assertThrows(BusinessException.class,
                () -> FileCenterContinuationTokenCodec.decode(encoded, 11L, "other/", "报告 %?#"));
        assertThrows(BusinessException.class,
                () -> FileCenterContinuationTokenCodec.decode(encoded, 11L, "目录/../", "other"));
    }

    @Test
    void treatsMissingTokensAsFirstPageAndRejectsMalformedTokens() {
        assertNull(FileCenterContinuationTokenCodec.decode(null, 1L, "", ""));
        assertNull(FileCenterContinuationTokenCodec.decode(" ", 1L, "", ""));
        assertThrows(BusinessException.class,
                () -> FileCenterContinuationTokenCodec.decode("not-valid-base64!", 1L, "", ""));
    }
}
