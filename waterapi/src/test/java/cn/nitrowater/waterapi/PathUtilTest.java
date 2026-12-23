package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.utils.PathUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link PathUtil} file lookup helpers.
 */
class PathUtilTest {

    @Test
    void fileExistsChecksDirectChildren(@TempDir Path tempDir) throws Exception {
        File directory = tempDir.toFile();
        File config = new File(directory, "config.yml");

        assertTrue(config.createNewFile(), "test setup must create config.yml");
        assertTrue(PathUtil.fileExists(directory, "config.yml"));
        assertFalse(PathUtil.fileExists(directory, "missing.yml"));
        assertFalse(PathUtil.fileExists(new File(directory, "nested"), "config.yml"));
    }

    @Test
    void fileExistsRejectsMissingArguments() {
        assertFalse(PathUtil.fileExists(null, "config.yml"));
        assertFalse(PathUtil.fileExists(new File("."), null));
        assertFalse(PathUtil.fileExists(new File("."), ""));
    }
}
