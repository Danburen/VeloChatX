package cn.nitrowater.waterapi.domain.config.application;

import cn.nitrowater.waterapi.domain.config.migration.ConfigMigrationManager;
import cn.nitrowater.waterapi.domain.config.migration.MigrationResult;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.kernel.services.PluginMessageService;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.shared.common.KernelMessage;
import cn.nitrowater.waterapi.domain.shared.config.ConfigParser;
import cn.nitrowater.waterapi.utils.PathUtil;
import cn.nitrowater.waterapi.utils.diff.ConfigDiff;
import cn.nitrowater.waterapi.utils.diff.YamlConfigDiffer;
import cn.nitrowater.waterapi.utils.diff.YamlConfigMerger;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Updates (supplements) a config file on disk towards the shipped default,
 * <b>preserving comments and formatting</b>.
 *
 * <p>Behaviour:</p>
 * <ul>
 *   <li>keys the user is missing are inserted (with their shipped comments);</li>
 *   <li>values the user changed are kept (non-destructive); {@code config-version} is the
 *       exception and always tracks the shipped value;</li>
 *   <li>keys the user added, and all existing comments, are kept;</li>
 *   <li>the original file is backed up before writing.</li>
 * </ul>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class ConfigFileUpdater {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String BACKUP_DIR = "bak";

    private final Storage storage;
    private final LocaleConfig localeConfig;
    private final LoggerService loggerService;
    private final FileExtension extension;
    private final ConfigParser parser;
    private final PluginMessageService pluginMessageService;
    /** User-owned config subtrees that must never be rewritten (see {@link YamlConfigDiffer}). */
    private final Set<String> dynamicPaths;

    public ConfigFileUpdater(Storage storage, LocaleConfig localeConfig, LoggerService loggerService,
                             FileExtension extension, ConfigParser parser,
                             PluginMessageService pluginMessageService) {
        this(storage, localeConfig, loggerService, extension, parser, pluginMessageService, Set.of());
    }

    public ConfigFileUpdater(Storage storage, LocaleConfig localeConfig, LoggerService loggerService,
                             FileExtension extension, ConfigParser parser,
                             PluginMessageService pluginMessageService,
                             Set<String> dynamicPaths) {
        this.storage = storage;
        this.localeConfig = localeConfig;
        this.loggerService = loggerService;
        this.extension = extension;
        this.parser = parser;
        this.pluginMessageService = pluginMessageService;
        this.dynamicPaths = dynamicPaths == null ? Set.of() : dynamicPaths;
    }

    /**
     * Key-level diff between the shipped default and the <b>on-disk</b> config file, without
     * modifying anything.
     * <p>This is the read-only counterpart of {@link #update(String)} and reads the exact same
     * sources (the physical file and the shipped resource), so a {@code diff} report and an
     * {@code update} always agree.</p>
     *
     * @param baseName config file base name (e.g. {@code config}, {@code broadcast})
     * @return the diffs (base = shipped resource, target = on-disk file); empty when the file is
     *         absent, has no shipped resource, or the format is unsupported
     * @throws IOException when the file cannot be read
     */
    public List<ConfigDiff> diff(String baseName) throws IOException {
        Source source = read(baseName);
        return source == null ? List.of() : diff(source);
    }

    /**
     * Update a config file towards the shipped default.
     * <p>Applies key/value supplements first and also fills missing template comments;
     * user values and user comments are preserved. Comment-only changes still rewrite the
     * file (with a backup) even though the returned key diffs are empty.</p>
     *
     * @param baseName config file base name (e.g. {@code config}, {@code broadcast})
     * @return key diffs applied and whether the file changed; {@code changed=false} when
     *         already up to date
     * @throws IOException when the file cannot be read or written
     */
    public ConfigUpdateResult update(String baseName) throws IOException {
        Source source = read(baseName);
        if (source == null) {
            return ConfigUpdateResult.none();
        }
        List<String> userLines = split(source.userRaw(), source.newline());
        List<String> mergedBody = YamlConfigMerger.merge(
                userLines,
                split(source.shippedRaw(), source.shippedNewline()),
                source.userData(),
                source.shippedData(),
                null,
                YamlConfigMerger.DEFAULT_SYNC_PATHS,
                dynamicPaths
        );
        if (mergedBody.equals(userLines)) {
            return ConfigUpdateResult.none();
        }
        List<ConfigDiff> diffs = diff(source);
        File file = new File(storage.getDefaultFolder(), baseName + "." + extension.getExt());
        File backup = backup(file);
        List<String> merged = new ArrayList<>(header(baseName, backup));
        merged.addAll(mergedBody);
        storage.writeText(file, String.join(source.newline(), merged) + source.newline());
        return ConfigUpdateResult.changed(diffs);
    }

    /**
     * Direction: base = shipped jar config, target = on-disk config, so REMOVED marks keys that
     * are missing from the user's file and would be inserted by the update.
     */
    private List<ConfigDiff> diff(Source source) {
        return YamlConfigDiffer.diff(source.shippedData(), source.userData(), true,
                dynamicPaths);
    }

    /**
     * Read and parse the on-disk file and its shipped resource, or {@code null} when the file is
     * absent / the shipped resource is missing / the format is not self-updatable.
     * <p>Shared by {@link #diff(String)} and {@link #update(String)} so both use identical
     * sources.</p>
     */
    private Source read(String baseName) throws IOException {
        // The merge below is YAML-text based, so any other format would be corrupted.
        // ConfigService excludes non-YAML formats from self-update by default (isSelfUpdatable).
        if (extension != FileExtension.YML) {
            loggerService.warning("Self-update is only supported for YAML config files: " + baseName);
            return null;
        }
        File file = new File(storage.getDefaultFolder(), baseName + "." + extension.getExt());
        if (!file.exists()) {
            return null;
        }
        String userRaw = storage.readText(file);
        String newline = userRaw.contains("\r\n") ? "\r\n" : "\n";

        URL resource = storage.getResource(resourcePath(baseName));
        if (resource == null) {
            loggerService.warning("Shipped config resource not found for: " + baseName);
            return null;
        }
        String shippedRaw;
        try (InputStream is = resource.openStream()) {
            shippedRaw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
        String shippedNewline = shippedRaw.contains("\r\n") ? "\r\n" : "\n";

        Map<String, Object> userData = parse(userRaw);
        Map<String, Object> shippedData = parse(shippedRaw);
        return new Source(userRaw, shippedRaw, userData, shippedData, newline, shippedNewline);
    }

    /** The two parsed documents plus their raw text and newline style. */
    private record Source(String userRaw, String shippedRaw,
                          Map<String, Object> userData, Map<String, Object> shippedData,
                          String newline, String shippedNewline) {
    }

    private String resourcePath(String baseName) {
        // Use the same bootstrap chain the file was created with, so the shipped source
        // matches the language of the on-disk file.
        if (localeConfig != null) {
            for (String lang : localeConfig.getBootstrapLanguageChain()) {
                String path = PathUtil.buildResourcePath(baseName, lang + "." + extension.getExt());
                if (storage.getResource(path) != null) {
                    return path;
                }
            }
        }
        return PathUtil.buildResourcePath(baseName, extension.getExt());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parse(String raw) throws IOException {
        Map<String, Object> data = parser.parse(
                new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8))
        );
        return data == null ? Map.of() : data;
    }

    /**
     * Migrate a config file: run the manager's pending migrations on a copy of the parsed data,
     * then apply the before→after difference as a <b>comment-preserving</b> text patch. The
     * original is backed up before writing. {@code dryRun} computes the result without writing.
     *
     * <p>This reuses the same {@link #read} machinery, backup and text-merge as
     * {@link #update(String)}; the only difference is that the patch is driven by the migration's
     * data diff rather than the shipped template.</p>
     *
     * @param baseName config file base name (e.g. {@code config})
     * @param manager  the migration manager (SemVer targets + ordering)
     * @param dryRun   when {@code true}, nothing is written
     * @return the migration result
     * @throws IOException when the file cannot be read or written
     */
    public MigrationResult migrate(String baseName, ConfigMigrationManager manager, boolean dryRun) throws IOException {
        // The text patch below is YAML-based, so any other format would be corrupted.
        if (extension != FileExtension.YML) {
            loggerService.warning("Config migration is only supported for YAML config files: " + baseName);
            return MigrationResult.none(baseName);
        }
        UserDoc doc = readUser(baseName);
        if (doc == null) {
            return MigrationResult.none(baseName);
        }
        Map<String, Object> before = doc.data();
        Map<String, Object> after = deepCopy(before);
        String fromVersion = manager.currentVersion(before).toString();
        boolean hadPending = manager.hasPending(before);
        manager.migrate(after);
        MigrationResult result = new MigrationResult(baseName, fromVersion,
                manager.currentVersion(after).toString(), hadPending);
        if (!result.hasChanges() || dryRun) {
            return result;
        }
        File file = doc.file();
        File backup = backup(file);
        List<String> migrated = YamlConfigMerger.mergeDataDiff(
                split(doc.raw(), doc.newline()), before, after, Set.of(), header(baseName, backup));
        storage.writeText(file, String.join(doc.newline(), migrated) + doc.newline());
        return result;
    }

    /** Read only the on-disk file (no shipped resource), for migration. */
    private UserDoc readUser(String baseName) throws IOException {
        File file = new File(storage.getDefaultFolder(), baseName + "." + extension.getExt());
        if (!file.exists()) {
            return null;
        }
        String raw = storage.readText(file);
        String newline = raw.contains("\r\n") ? "\r\n" : "\n";
        return new UserDoc(file, raw, newline, parse(raw));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepCopy(Map<String, Object> in) {
        Map<String, Object> out = new LinkedHashMap<>();
        in.forEach((key, value) -> out.put(key, copyValue(value)));
        return out;
    }

    private static Object copyValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((key, val) -> out.put(String.valueOf(key), copyValue(val)));
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object element : list) {
                out.add(copyValue(element));
            }
            return out;
        }
        return value;
    }

    /** The on-disk document used by migrations. */
    private record UserDoc(File file, String raw, String newline, Map<String, Object> data) {
    }

    private File backup(File file) throws IOException {
        // Rolling single backup inside a dedicated "bak" folder next to the config files,
        // so repeated updates do not accumulate timestamped copies.
        File backupDir = new File(file.getParentFile(), BACKUP_DIR);
        if (!backupDir.exists() && !backupDir.mkdirs()) {
            throw new IOException("Failed to create backup directory: " + backupDir.getAbsolutePath());
        }
        File backup = new File(backupDir, file.getName() + ".bak");
        Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return backup;
    }

    private List<String> header(String baseName, File backup) {
        String title = message(KernelMessage.CONFIG_UPDATE_HEADER_TITLE);
        String time = message(KernelMessage.CONFIG_UPDATE_HEADER_TIME, LocalDateTime.now().format(STAMP));
        String file = message(KernelMessage.CONFIG_UPDATE_HEADER_FILE,
                baseName + "." + extension.getExt());
        String note = message(KernelMessage.CONFIG_UPDATE_HEADER_NOTE);
        String backupLine = message(KernelMessage.CONFIG_UPDATE_HEADER_BACKUP,
                BACKUP_DIR + "/" + backup.getName());

        List<String> lines = new ArrayList<>();
        lines.add("# ==================== " + title + " ====================");
        lines.add("# " + time);
        lines.add("# " + file);
        lines.add("# " + note);
        lines.add("# " + backupLine);
        lines.add("# ======================================================");
        return lines;
    }

    /**
     * Resolve an i18n message for the update header.
     * <p>Falls back to the message key when no message service is bound.</p>
     */
    private String message(KernelMessage key, Object... args) {
        if (pluginMessageService == null) {
            return key.getKey();
        }
        return pluginMessageService.getPluginMessage(key.getKey(), args);
    }

    private static List<String> split(String raw, String newline) {
        String body = raw.endsWith(newline) ? raw.substring(0, raw.length() - newline.length()) : raw;
        return new ArrayList<>(Arrays.asList(body.split(Pattern.quote(newline), -1)));
    }
}
