package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.application.ConfigFileUpdater;
import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import org.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import org.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.kernel.services.PluginMessageService;
import org.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;
import org.nitrowater.waterapi.domain.shared.config.YamlConfigParser;
import org.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test for the config self-update (supplement) flow.
 */
class ConfigFileUpdaterTest {

    /** Minimal message service stub: returns the key (formatted) so the i18n path is exercised. */
    private static PluginMessageService messages() {
        return new PluginMessageService() {
            @Override
            public String getPluginMessage(String key) {
                return key;
            }

            @Override
            public String getPluginMessage(String key, Object... args) {
                return MessageFormat.format(key, args);
            }

            @Override
            public void loadLocale(String lang) {
            }

            @Override
            public String getPluginMessage(MessageTemplate templateKey) {
                return templateKey.getKey();
            }

            @Override
            public String getPluginMessage(MessageTemplate messageTemplate, Object... args) {
                return messageTemplate.getKey();
            }

            @Override
            public void reload() {
            }
        };
    }

    @Test
    void supplementsFileInPlacePreservesUserValuesAndCreatesBackup() throws Exception {
        Path dir = Files.createTempDirectory("vcx-updater");
        Path userFile = dir.resolve("demo.yml");
        Files.writeString(userFile, String.join("\n",
                "# my demo",
                "config-version: 2.0.2",
                "tab-list:",
                "  enable: true",
                "  interval: 2000   # mine",
                "  my-extra: hello"
        ), StandardCharsets.UTF_8);

        Storage storage = new Storage(
                new FileSystemAccessor(),
                new JarResourceAccessor(getClass().getClassLoader()),
                dir.toFile()
        );
        ConfigFileUpdater updater = new ConfigFileUpdater(
                storage,
                new LocaleConfig("zh", List.of("zh")),
                new JavaLoggerServiceImpl("vcx-test"),
                FileExtension.YML,
                new YamlConfigParser(),
                messages()
        );

        List<ConfigDiff> applied = updater.update("demo");
        assertFalse(applied.isEmpty(), "diffs must be reported when the file is out of date");

        String result = Files.readString(userFile, StandardCharsets.UTF_8);
        assertTrue(result.contains("config-update-header.title"), "i18n update header must be prepended");
        assertTrue(result.contains("config-version: 2.0.3"), "config-version must track the shipped value");
        assertTrue(result.contains("refresh-ratio: 0.5"), "missing key must be added");
        assertTrue(result.contains("# ratio"), "shipped comment of the missing key must be carried over");
        assertTrue(result.contains("interval: 2000"), "changed value must be kept");
        assertFalse(result.contains("interval: 1000"), "changed value must NOT be overwritten");
        assertTrue(result.contains("my-extra: hello"), "user-only key must be kept");
        assertTrue(result.contains("# my demo"), "user's own comment must be preserved");

        assertTrue(Files.exists(dir.resolve("bak").resolve("demo.yml.bak")),
                "a rolling single backup must be created under bak/");
    }

    @Test
    void alreadyUpToDateFileIsNotRewritten() throws Exception {
        Path dir = Files.createTempDirectory("vcx-updater-noop");
        Path userFile = dir.resolve("demo.yml");
        Files.writeString(userFile, String.join("\n",
                "config-version: 2.0.3",
                "tab-list:",
                "  enable: true",
                "  refresh-ratio: 0.5   # ratio",
                "  interval: 1000"
        ), StandardCharsets.UTF_8);

        Storage storage = new Storage(
                new FileSystemAccessor(),
                new JarResourceAccessor(getClass().getClassLoader()),
                dir.toFile()
        );
        ConfigFileUpdater updater = new ConfigFileUpdater(
                storage,
                new LocaleConfig("zh", List.of("zh")),
                new JavaLoggerServiceImpl("vcx-test"),
                FileExtension.YML,
                new YamlConfigParser(),
                messages()
        );

        List<ConfigDiff> applied = updater.update("demo");

        assertTrue(applied.isEmpty(), "no diffs expected for an up-to-date file");
        assertFalse(Files.exists(dir.resolve("bak")),
                "no backup folder should be created when nothing changes");
    }
}
