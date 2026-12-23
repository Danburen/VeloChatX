package cn.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import cn.nitrowater.waterapi.domain.config.application.ConfigFileUpdater;
import cn.nitrowater.waterapi.domain.config.application.ConfigUpdateResult;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import cn.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.kernel.services.PluginMessageService;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.shared.common.MessageTemplate;
import cn.nitrowater.waterapi.domain.shared.config.YamlConfigParser;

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

        ConfigUpdateResult update = updater.update("demo");
        assertTrue(update.changed(), "the file must be reported as changed");
        assertFalse(update.diffs().isEmpty(), "diffs must be reported when the file is out of date");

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
                "# demo shipped config used by ConfigFileUpdaterTest",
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

        ConfigUpdateResult update = updater.update("demo");

        assertFalse(update.changed(), "no change expected for an up-to-date file");
        assertTrue(update.diffs().isEmpty(), "no diffs expected for an up-to-date file");
        assertFalse(Files.exists(dir.resolve("bak")),
                "no backup folder should be created when nothing changes");
    }

    @Test
    void commentOnlySupplementWritesFileWithoutKeyDiffs() throws Exception {
        Path dir = Files.createTempDirectory("vcx-updater-comments");
        Path userFile = dir.resolve("demo.yml");
        // Same keys and values as shipped, but missing the shipped leading/inline comments.
        Files.writeString(userFile, String.join("\n",
                "config-version: 2.0.3",
                "tab-list:",
                "  enable: true",
                "  refresh-ratio: 0.5",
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

        assertTrue(updater.diff("demo").isEmpty(), "diff must ignore comments");

        ConfigUpdateResult update = updater.update("demo");

        assertTrue(update.changed(), "comment-only supplement must still rewrite the file");
        assertTrue(update.diffs().isEmpty(), "diff result must stay key/value-only");
        String result = Files.readString(userFile, StandardCharsets.UTF_8);
        assertTrue(result.contains("# demo shipped config used by ConfigFileUpdaterTest"),
                "missing leading shipped comment must be supplemented");
        assertTrue(result.contains("refresh-ratio: 0.5  # ratio"),
                "missing inline shipped comment must be supplemented");
        assertTrue(Files.exists(dir.resolve("bak").resolve("demo.yml.bak")),
                "comment-only update must also create a backup");
    }
}
