package com.panda.service.impl;

import com.panda.file.application.service.impl.SystemOssConfigServiceImpl;
import com.panda.file.domain.repository.SystemOssConfigRepository;
import org.mockito.Mockito;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.vo.oss.LocalDirBrowseVO;
import com.panda.file.application.service.SystemOssConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemOssConfigLocalDirListingTest {

    private final SystemOssConfigServiceImpl service = new SystemOssConfigServiceImpl(Mockito.mock(SystemOssConfigRepository.class));

    @Test
    void listsSubdirectoriesOnlyAndSortedCaseInsensitively(@TempDir Path temp) throws IOException {
        Files.createDirectory(temp.resolve("Zeta"));
        Files.createDirectory(temp.resolve("alpha"));
        Files.createFile(temp.resolve("file.txt"));

        LocalDirBrowseVO vo = service.listLocalDirectories(temp.toString());

        assertEquals(temp.toString(), vo.getPath());
        assertEquals(2, vo.getDirectories().size());
        assertEquals("alpha", vo.getDirectories().get(0).getName());
        assertEquals("Zeta", vo.getDirectories().get(1).getName());
        assertEquals(temp.resolve("Zeta").toString(), vo.getDirectories().get(1).getPath());
        assertNotNull(vo.getParent());
    }

    @Test
    void rejectsRelativeOrMissingPaths(@TempDir Path temp) {
        assertThrows(BusinessException.class, () -> service.listLocalDirectories("relative/path"));
        assertThrows(BusinessException.class,
                () -> service.listLocalDirectories(temp.resolve("no-such-dir-xyz").toString()));
    }

    @Test
    void driveRootListingHasNoParent() {
        LocalDirBrowseVO roots = service.listLocalDirectories(null);

        assertNotNull(roots);
        assertNull(roots.getPath());
        assertNull(roots.getParent());
        assertTrue(roots.getDirectories().size() >= 1);
    }

    @Test
    void parentNavigationNavigatesToParentDirectory(@TempDir Path temp) throws IOException {
        Files.createDirectory(temp.resolve("child"));

        LocalDirBrowseVO child = service.listLocalDirectories(temp.resolve("child").toString());
        assertEquals(temp.resolve("child").toString(), child.getPath());

        LocalDirBrowseVO parent = service.listLocalDirectories(child.getParent());
        assertEquals(temp.toString(), parent.getPath());
        assertTrue(parent.getDirectories().stream()
                .anyMatch(entry -> "child".equals(entry.getName())));
    }
}
