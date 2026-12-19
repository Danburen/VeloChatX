package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.application.ConfigFileUpdater;
import org.nitrowater.waterapi.domain.config.application.ConfigManager;
import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.config.migration.ConfigMigration;
import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import org.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import org.nitrowater.waterapi.domain.shared.common.SemVer;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;
import org.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks {@link ConfigManager#supplement(String)} ordering: a registered pending migration
 * must be written <b>before</b> the shipped-template update runs, and exactly one reload
 * happens after both steps (suppressing the intermediate reload the standalone migrate path
 * would otherwise do).
 */
class ConfigManagerSupplementOrderTest {

    @Test
    void supplementRunsPendingMigrationBeforeUpdateAndReloadsOnce() throws Exception {
        Path dir = Files.createTempDirectory("vcx-supplement-order");
        // Pending migration (no config-version) + missing shipped key (refresh-ratio).
        Files.writeString(dir.resolve("demo.yml"), String.join("\n",
                "legacy-key: hello",
                "tab-list:",
                "  enable: true",
                "  interval: 2000"
        ), StandardCharsets.UTF_8);

        Storage storage = new Storage(
                new FileSystemAccessor(),
                new JarResourceAccessor(getClass().getClassLoader()),
                dir.toFile()
        );
        ConfigManager manager = new ConfigManager(
                storage,
                new JavaLoggerServiceImpl("vcx-order-test"),
                null,
                () -> new LocaleConfig("zh", List.of("zh"))
        );

        AtomicInteger reloads = new AtomicInteger();
        AtomicReference<String> diskWhenUpdateRan = new AtomicReference<>();

        ConfigService stub = new ConfigService() {
            @Override
            public ConfigData getConfigData() {
                return new FileConfigData(Map.of());
            }

            @Override
            public String getConfigBaseName() {
                return "demo";
            }

            @Override
            public void reload() {
                reloads.incrementAndGet();
            }

            @Override
            public List<ConfigDiff> supplement(ConfigFileUpdater updater) throws IOException {
                // Snapshot the on-disk file the moment update starts: migration must already
                // have been flushed, otherwise shipped keys could shadow the migration.
                diskWhenUpdateRan.set(Files.readString(dir.resolve("demo.yml")));
                return updater.update(getConfigBaseName());
            }
        };
        manager.register(stub);
        manager.registerMigrations("demo", List.of(new ConfigMigration() {
            @Override
            public SemVer version() {
                return new SemVer(2, 1, 0);
            }

            @Override
            public void migrate(Map<String, Object> data) {
                data.remove("legacy-key");
                data.put("migrated", true);
            }
        }));

        manager.supplement("demo");

        String duringUpdate = diskWhenUpdateRan.get();
        assertNotNull(duringUpdate, "update step must run");
        assertFalse(duringUpdate.contains("legacy-key"),
                "migration must run (and write) before the shipped-template update");
        assertTrue(duringUpdate.contains("migrated"),
                "migration transform must already be on disk when update starts");

        String finalText = Files.readString(dir.resolve("demo.yml"));
        assertTrue(finalText.contains("refresh-ratio"),
                "update must still add missing shipped keys after the migration");
        assertFalse(finalText.contains("legacy-key"),
                "migrated-away key must not reappear after update");
        assertTrue(finalText.contains("interval: 2000"),
                "user values must be preserved across migration + update");
        assertEquals(1, reloads.get(),
                "exactly one reload after migration+update (no intermediate reload)");
    }
}
