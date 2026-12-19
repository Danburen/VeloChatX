package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.application.ConfigManager;
import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import org.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.kernel.services.meta.ConfigDiffMeta;
import org.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;
import org.nitrowater.waterapi.utils.diff.ConfigDiff;
import org.nitrowater.waterapi.utils.diff.DiffType;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks the config-diff source used by {@code /<cmd> config diff} and the startup missing-keys
 * check: the shipped jar config is the base and the <b>on-disk</b> file is the target — the
 * in-memory {@link ConfigData} must be ignored, so a {@code diff} and an {@code update} agree.
 */
class ConfigDiffDirectionTest {

    /**
     * The shipped base name {@code demo} resolves to {@code demo/zh.yml} (see test resources):
     * it declares {@code config-version} and {@code tab-list.enable/refresh-ratio/interval}.
     */
    @Test
    void shippedConfigIsBaseAndOnDiskFileIsTargetIgnoringInMemoryData() throws Exception {
        Path dir = Files.createTempDirectory("vcx-diff-disk");
        // On-disk file omits tab-list.refresh-ratio (shipped-only) and adds user-only.
        Files.writeString(dir.resolve("demo.yml"), String.join("\n",
                "# user demo",
                "config-version: 2.0.3",
                "tab-list:",
                "  enable: true",
                "  interval: 1000",
                "user-only: 1"
        ), StandardCharsets.UTF_8);

        Storage storage = new Storage(
                new FileSystemAccessor(),
                new JarResourceAccessor(getClass().getClassLoader()),
                dir.toFile()
        );
        ConfigManager manager = new ConfigManager(
                storage,
                new JavaLoggerServiceImpl("vcx-diff-test"),
                null,
                () -> new LocaleConfig("zh", List.of("zh"))
        );

        // Deliberately wrong in-memory data: if the diff used it, none of the assertions hold.
        ConfigService stub = new ConfigService() {
            @Override
            public ConfigData getConfigData() {
                Map<String, Object> inMemoryOnly = new HashMap<>();
                inMemoryOnly.put("totally-in-memory-only", true);
                return new FileConfigData(inMemoryOnly);
            }

            @Override
            public String getConfigBaseName() {
                return "demo";
            }

            @Override
            public void reload() {
            }
        };

        List<ConfigDiffMeta> metas = manager.diffOnDisk(List.of(stub));

        assertEquals(1, metas.size());
        List<ConfigDiff> diffs = metas.get(0).getConfigDiffs();

        assertTrue(has(diffs, "tab-list.refresh-ratio", DiffType.REMOVED),
                "key present only in the shipped default must be REMOVED (missing on disk)");
        assertTrue(has(diffs, "user-only", DiffType.ADDED),
                "key present only on disk must be ADDED");
        assertFalse(has(diffs, "totally-in-memory-only", DiffType.ADDED),
                "in-memory ConfigData must NOT be used as the diff target");
        assertFalse(has(diffs, "config-version", DiffType.CHANGED));
    }

    private static boolean has(List<ConfigDiff> diffs, String path, DiffType type) {
        return diffs.stream().anyMatch(d -> d.getPath().equals(path) && d.getType() == type);
    }
}
