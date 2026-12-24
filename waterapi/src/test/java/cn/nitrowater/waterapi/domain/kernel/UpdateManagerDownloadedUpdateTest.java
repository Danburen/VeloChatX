package cn.nitrowater.waterapi.domain.kernel;

import cn.nitrowater.waterapi.domain.infra.web.DownloadableFile;
import cn.nitrowater.waterapi.domain.kernel.services.meta.PluginUpdateMeta;
import cn.nitrowater.waterapi.domain.shared.common.SemVer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateManagerDownloadedUpdateTest {

    @TempDir
    Path tempDir;

    @Test
    void completeExistingDownloadSkipsDownload() throws Exception {
        File target = tempDir.resolve("VeloChatX-3.0.0.jar").toFile();
        Files.write(target.toPath(), new byte[]{1, 2, 3, 4});

        assertTrue(UpdateManager.isDownloadedUpdateComplete(target, updateMeta(4L)));
    }

    @Test
    void unknownExpectedSizeTrustsNonEmptyFile() throws Exception {
        File target = tempDir.resolve("VeloChatX-3.0.0.jar").toFile();
        Files.write(target.toPath(), new byte[]{1});

        assertTrue(UpdateManager.isDownloadedUpdateComplete(target, updateMeta(0L)));
    }

    @Test
    void partialDownloadIsNotTreatedAsComplete() throws Exception {
        File target = tempDir.resolve("VeloChatX-3.0.0.jar").toFile();
        Files.write(target.toPath(), new byte[]{1, 2});

        assertFalse(UpdateManager.isDownloadedUpdateComplete(target, updateMeta(4L)));
    }

    @Test
    void missingOrEmptyFileIsNotTreatedAsComplete() throws Exception {
        File missing = tempDir.resolve("VeloChatX-3.0.0.jar").toFile();
        assertFalse(UpdateManager.isDownloadedUpdateComplete(missing, updateMeta(4L)));

        Files.createFile(missing.toPath());
        assertFalse(UpdateManager.isDownloadedUpdateComplete(missing, updateMeta(0L)));
    }

    private static PluginUpdateMeta updateMeta(long fileSize) throws Exception {
        DownloadableFile file = new DownloadableFile(
                "VeloChatX-3.0.0.jar",
                fileSize,
                new URL("https://example.com/VeloChatX-3.0.0.jar")
        );
        return PluginUpdateMeta.success(
                SemVer.parse("2.1.1"),
                SemVer.parse("3.0.0"),
                true,
                file,
                ""
        );
    }
}
