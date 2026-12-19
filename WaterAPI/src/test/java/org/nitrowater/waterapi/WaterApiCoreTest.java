package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.infra.web.DownloadableFile;
import org.nitrowater.waterapi.domain.kernel.services.meta.PluginUpdateMeta;
import org.nitrowater.waterapi.domain.shared.common.BatchActionResult;
import org.nitrowater.waterapi.domain.shared.common.SemVer;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Simple smoke tests for the refactored WaterAPI core components.
 */
class WaterApiCoreTest {

    @Test
    void batchActionResultKeepsSuccessAndFailSeparate() {
        BatchActionResult<String> result =
                BatchActionResult.success(true, List.of("ok-1", "ok-2"), List.of("bad-1"));

        assertTrue(result.isSuccess());
        assertTrue(result.isAllSuccess());
        assertEquals(List.of("ok-1", "ok-2"), result.getSuccessDataIdxs());
        assertEquals(List.of("bad-1"), result.getFailDataIdxs());
    }

    @Test
    void batchActionResultFailIsNotAllSuccess() {
        BatchActionResult<String> result = BatchActionResult.fail(List.of("ok-1"), List.of("bad-1"));

        assertFalse(result.isSuccess());
        assertFalse(result.isAllSuccess());
        assertEquals(List.of("ok-1"), result.getSuccessDataIdxs());
        assertEquals(List.of("bad-1"), result.getFailDataIdxs());
    }

    @Test
    void pluginUpdateMetaNilNewMeansNoNewVersion() {
        PluginUpdateMeta meta = PluginUpdateMeta.ofNilNew();

        assertTrue(meta.getIsSuccess());
        assertFalse(meta.isNewVersionAvailable());
        assertNull(meta.getLatestVersion());
    }

    @Test
    void pluginUpdateMetaSuccessHoldsVersionAndFile() throws Exception {
        DownloadableFile file =
                new DownloadableFile("VeloChatX.jar", 123L, new URL("https://example.com/VeloChatX.jar"));

        PluginUpdateMeta meta = PluginUpdateMeta.success(
                SemVer.parse("1.0.0"),
                SemVer.parse("1.1.0"),
                true,
                file,
                "raw changelog"
        );

        assertTrue(meta.getIsSuccess());
        assertTrue(meta.isNewVersionAvailable());
        assertEquals("1.1.0", meta.getLatestVersion().toString());
        assertEquals(123L, meta.getDownloadableFile().getFileSize());
        assertEquals("raw changelog", meta.getChangeLogRaw());
    }

    @Test
    void fileConfigDataReadsNestedKeysAndTypedValues() {
        Map<String, Object> banWords = new HashMap<>();
        banWords.put("enable", true);
        banWords.put("words", "fuck,damn");

        Map<String, Object> root = new HashMap<>();
        root.put("ban-words", banWords);

        FileConfigData data = new FileConfigData(root);

        assertTrue(data.getBoolean("ban-words.enable", false));
        assertEquals("fuck,damn", data.getString("ban-words.words", ""));
        assertEquals("fuck,damn", data.get("ban-words.words", ""));
        assertEquals(root, data.getData());
    }

    @Test
    void fileConfigDataFallsBackWhenKeyMissing() {
        FileConfigData data = new FileConfigData(new HashMap<>());

        assertFalse(data.getBoolean("missing.enable", false));
        assertEquals("fallback", data.getString("missing.value", "fallback"));
        Integer number = data.get("missing.number", 42);
        assertEquals(42, number.intValue());
    }
}
