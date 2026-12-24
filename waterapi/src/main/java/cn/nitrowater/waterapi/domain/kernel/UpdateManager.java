package cn.nitrowater.waterapi.domain.kernel;

import cn.nitrowater.waterapi.domain.config.application.ConfigService;
import cn.nitrowater.waterapi.domain.config.audit.ConfigNote;
import cn.nitrowater.waterapi.domain.config.migration.MigrationResult;
import cn.nitrowater.waterapi.domain.kernel.services.UpdateService;
import cn.nitrowater.waterapi.domain.kernel.services.meta.ConfigDiffMeta;
import cn.nitrowater.waterapi.domain.kernel.services.meta.ConfigFileVersionMeta;
import cn.nitrowater.waterapi.domain.kernel.services.meta.PluginUpdateMeta;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.logger.MessageLoggerService;
import cn.nitrowater.waterapi.domain.shared.common.KernelMessage;
import cn.nitrowater.waterapi.domain.shared.common.SemVer;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.plugin.PluginContext;
import cn.nitrowater.waterapi.utils.diff.ConfigDiff;
import cn.nitrowater.waterapi.utils.diff.DiffType;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Owns the update-check orchestration: plugin release check (with optional auto download) and
 * config file version comparison.
 * <p>The {@link Kernel} only orchestrates and delegates here, so the update logic (and its
 * callbacks) live in one place.</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class UpdateManager {

    private final UpdateService updateService;
    private final LoggerService loggerService;
    private final MessageLoggerService messageLoggerService;
    private final PluginContext pluginContext;
    private final File pluginFolder;
    private final Supplier<Config> kernelConfigSupplier;
    private final Supplier<List<ConfigService>> configServicesSupplier;
    /** Supplies the on-disk config diffs (same source as {@code config update}). */
    private final Supplier<List<ConfigDiffMeta>> configDiffsSupplier;

    public UpdateManager(UpdateService updateService,
                         LoggerService loggerService,
                         MessageLoggerService messageLoggerService,
                         PluginContext pluginContext,
                         File pluginFolder,
                         Supplier<Config> kernelConfigSupplier,
                         Supplier<List<ConfigService>> configServicesSupplier,
                         Supplier<List<ConfigDiffMeta>> configDiffsSupplier) {
        this.updateService = updateService;
        this.loggerService = loggerService;
        this.messageLoggerService = messageLoggerService;
        this.pluginContext = pluginContext;
        this.pluginFolder = pluginFolder;
        this.kernelConfigSupplier = kernelConfigSupplier;
        this.configServicesSupplier = configServicesSupplier;
        this.configDiffsSupplier = configDiffsSupplier == null ? List::of : configDiffsSupplier;
    }

    /**
     * Check for plugin and config updates, acting on the results.
     *
     * @param commandLabel command label shown in the config update hint, e.g. {@code /velochatx}
     */
    public void check(String commandLabel) {
        Config kernelConfig = kernelConfigSupplier.get();
        if (kernelConfig == null || !kernelConfig.getBoolean(KernelConfigKey.CHECK_UPDATE)) {
            return;
        }
        checkPluginUpdate(kernelConfig);
    }

    /**
     * Aggregated "config needs attention" notes for version lag + missing keys + pending
     * migrations, merged <b>per file</b> so the admin sees at most one line (and one remedy)
     * for a single upgrade.
     *
     * @param commandLabel       command label for remedy hints, e.g. {@code /velochatx}
     * @param pendingMigrations dry-run results that reported {@code hasChanges()}
     * @return one note per file (plus notes for files with only one signal)
     */
    public List<ConfigNote> attentionNotes(String commandLabel, List<MigrationResult> pendingMigrations) {
        return composeAttentionNotes(
                commandLabel,
                configVersionMetas(),
                missingKeyIssues(),
                pendingMigrations,
                this::message);
    }

    /**
     * Pure merge of the three attention signals. Package-visible for tests; production entry
     * point is {@link #attentionNotes(String, List)}.
     *
     * @param messageFn localizes a {@link KernelMessage} with its args
     */
    static List<ConfigNote> composeAttentionNotes(
            String commandLabel,
            List<ConfigFileVersionMeta> versions,
            List<MissingKeysIssue> missingIssues,
            List<MigrationResult> pendingMigrations,
            MessageFn messageFn) {
        Map<String, FileAttention> byFile = new LinkedHashMap<>();

        if (versions != null) {
            for (ConfigFileVersionMeta meta : versions) {
                FileAttention f = byFile.computeIfAbsent(meta.getBasename(), FileAttention::new);
                f.current = meta.getCurrentVersion();
                f.latest = meta.getLatestVersion();
                f.outdated = f.current.isLessThan(f.latest);
                f.incompatible = f.current.isGreaterThan(f.latest);
            }
        }

        if (missingIssues != null) {
            for (MissingKeysIssue issue : missingIssues) {
                byFile.computeIfAbsent(issue.baseName(), FileAttention::new)
                        .missing.addAll(issue.keys());
            }
        }

        if (pendingMigrations != null) {
            for (MigrationResult result : pendingMigrations) {
                if (result == null || !result.hasChanges() || result.baseName() == null) {
                    continue;
                }
                FileAttention f = byFile.computeIfAbsent(result.baseName(), FileAttention::new);
                f.migrationPending = true;
                f.migFrom = result.fromVersion();
                f.migTo = result.toVersion();
            }
        }

        List<ConfigNote> notes = new ArrayList<>();
        for (FileAttention file : byFile.values()) {
            file.contribute(notes, commandLabel, messageFn);
        }
        return notes;
    }

    /** Localizes kernel messages; package-visible so tests can supply templates. */
    @FunctionalInterface
    interface MessageFn {
        String get(KernelMessage key, Object... args);
    }

    /** Missing keys for one config file. */
    record MissingKeysIssue(String baseName, List<String> keys) {
    }

    /** Version metas from the async checker; empty when disabled or the check fails. */
    private List<ConfigFileVersionMeta> configVersionMetas() {
        Config kernelConfig = kernelConfigSupplier.get();
        if (kernelConfig == null || !kernelConfig.getBoolean(KernelConfigKey.CHECK_UPDATE)) {
            return List.of();
        }
        try {
            return updateService.checkConfigVersions(configServicesSupplier.get()).join();
        } catch (RuntimeException e) {
            loggerService.debug("Config version check failed: " + e);
            return List.of();
        }
    }

    /** Missing-key issues keyed by config base name. */
    private List<MissingKeysIssue> missingKeyIssues() {
        List<MissingKeysIssue> issues = new ArrayList<>();
        List<ConfigDiffMeta> metas = configDiffsSupplier.get();
        if (metas == null || metas.isEmpty()) {
            return issues;
        }
        for (ConfigDiffMeta meta : metas) {
            List<String> missing = meta.getConfigDiffs().stream()
                    // base = shipped default, target = on-disk: keys present in the default but
                    // absent from the user's file are reported as REMOVED.
                    .filter(diff -> diff.getType() == DiffType.REMOVED)
                    .map(ConfigDiff::getPath)
                    .toList();
            if (!missing.isEmpty()) {
                issues.add(new MissingKeysIssue(meta.getBasename(), List.copyOf(missing)));
            }
        }
        return issues;
    }

    /**
     * All attention signals for one file. When two or more upgrade-related signals fire
     * together they collapse into a single "needs upgrade" note with {@code config update}
     * as the remedy (update runs pending migrations first, then supplements keys).
     */
    private static final class FileAttention {
        private final String baseName;
        private SemVer current;
        private SemVer latest;
        private boolean outdated;
        private boolean incompatible;
        private final List<String> missing = new ArrayList<>();
        private boolean migrationPending;
        private String migFrom;
        private String migTo;

        private FileAttention(String baseName) {
            this.baseName = baseName;
        }

        private void contribute(List<ConfigNote> out, String label, MessageFn messages) {
            int signals = (outdated ? 1 : 0)
                    + (missing.isEmpty() ? 0 : 1)
                    + (migrationPending ? 1 : 0);

            // File newer than shipped: dedicated note; still list other signals separately.
            if (incompatible && !outdated) {
                out.add(new ConfigNote(
                        messages.get(KernelMessage.CONFIG_VERSION_INCOMPATIBLE, baseName, current, latest),
                        label + " config update"));
                addRemainingSingles(out, label, messages, false);
                return;
            }

            SemVer target = latest;
            if (target == null && migTo != null) {
                try {
                    target = SemVer.parse(migTo);
                } catch (IllegalArgumentException ignored) {
                    target = null;
                }
            }

            if (signals >= 2 && target != null) {
                StringBuilder detail = new StringBuilder();
                if (!missing.isEmpty()) {
                    detail.append(messages.get(
                            KernelMessage.CONFIG_UPGRADE_MISSING_KEYS, String.join(", ", missing)));
                }
                if (migrationPending) {
                    detail.append(messages.get(KernelMessage.CONFIG_UPGRADE_MIGRATION));
                }
                out.add(new ConfigNote(
                        messages.get(KernelMessage.CONFIG_UPGRADE_NEEDED, baseName, target) + detail,
                        label + " config update"));
                return;
            }

            addRemainingSingles(out, label, messages, true);
        }

        /** Emit each remaining signal as its own note (single-signal path / leftovers). */
        private void addRemainingSingles(List<ConfigNote> out, String label, MessageFn messages,
                                         boolean includeVersion) {
            if (includeVersion && outdated) {
                out.add(new ConfigNote(
                        messages.get(KernelMessage.CONFIG_VERSION_OUTDATED, baseName, current, latest),
                        label + " config update"));
            }
            if (!missing.isEmpty()) {
                out.add(new ConfigNote(
                        messages.get(KernelMessage.CONFIG_MISSING_KEYS, baseName, String.join(", ", missing)),
                        label + " config update"));
            }
            if (migrationPending) {
                out.add(new ConfigNote(
                        messages.get(KernelMessage.CONFIG_MIGRATION_PENDING, baseName, migFrom, migTo),
                        label + " config migration " + baseName));
            }
        }
    }

    /** Resolve a kernel message in the server locale, falling back to the key. */
    private String message(KernelMessage key, Object... args) {
        if (messageLoggerService == null || messageLoggerService.getPluginMessageService() == null) {
            return key.getKey();
        }
        return messageLoggerService.getPluginMessageService().getPluginMessage(key.getKey(), args);
    }

    /**
     * Compare against the PLUGIN version (from plugin.yml), never the config file version,
     * otherwise a dev build newer than the last release is reported as outdated.
     * @param kernelConfig
     */
    private void checkPluginUpdate(Config kernelConfig) {
        String repo = pluginContext.getPluginName().toLowerCase();
        SemVer currentVersion = parsePluginVersion();
        loggerService.debug("Checking plugin update: repo={0}, currentVersion={1}", repo, currentVersion);

        loggerService.debug("Checking for plugin updates...");
        updateService.checkPluginUpdate(repo, currentVersion).thenAccept(updateMeta -> {
            if (!updateMeta.getIsSuccess()) {
                messageLoggerService.warn(
                        updateMeta.getErrorMessage().getTemplate(),
                        updateMeta.getErrorMessage().getArgs()
                );
                return;
            }
            loggerService.debug(
                    "Plugin update result: latest={0}, newVersionAvailable={1}",
                    updateMeta.getLatestVersion(), updateMeta.isNewVersionAvailable()
            );
            if (!updateMeta.isNewVersionAvailable()) {
                loggerService.debug("Plugin is up to date.");
                return;
            }

            // Place the update next to the running plugin jar (the server's plugins/ folder),
            // not inside the per-plugin data folder.
            File targetFile = new File(pluginFolder,
                    pluginContext.getPluginName() + "-" + updateMeta.getLatestVersion() + ".jar");
            loggerService.debug("Update download target: {0}", targetFile.getAbsolutePath());

            if (kernelConfig.get(KernelConfigKey.UPDATE_AUTO_DOWNLOAD)) {
                if (isDownloadedUpdateComplete(targetFile, updateMeta)) {
                    loggerService.debug("Update already downloaded, skipping: {0}", targetFile.getAbsolutePath());
                    messageLoggerService.warn(
                            KernelMessage.UPDATE_NEW_VERSION_ALREADY_DOWNLOADED_MESSAGE,
                            updateMeta.getLatestVersion(),
                            targetFile.getAbsolutePath()
                    );
                    return;
                }
                messageLoggerService.success(KernelMessage.UPDATE_NEW_VERSION_DOWNLOAD_MESSAGE, updateMeta.getLatestVersion());
                updateService.downloadUpdate(updateMeta, targetFile).thenAccept(success -> {
                    if (success) {
                        messageLoggerService.success(
                                KernelMessage.SUCCESSFULLY_DOWNLOAD_MESSAGE,
                                targetFile.getAbsolutePath()
                        );
                    } else {
                        messageLoggerService.warn(
                                KernelMessage.UPDATE_ERROR_DOWNLOAD_MESSAGE,
                                updateMeta.getDownloadableFile().getDownloadLink()
                        );
                    }
                });
            } else {
                messageLoggerService.auto(
                        KernelMessage.UPDATE_NEW_VERSION_INFO_MESSAGE,
                        updateMeta.getLatestVersion().toString()
                );
            }
        });
    }

    /**
     * Whether the target update jar is already fully downloaded. Partial files left by an
     * interrupted download are ignored so the next check can replace them.
     * Package-visible for tests.
     */
    static boolean isDownloadedUpdateComplete(File targetFile, PluginUpdateMeta updateMeta) {
        if (targetFile == null || !targetFile.isFile() || targetFile.length() <= 0) {
            return false;
        }
        long expectedSize = updateMeta == null || updateMeta.getDownloadableFile() == null
                ? 0L
                : updateMeta.getDownloadableFile().getFileSize();
        return expectedSize <= 0 || targetFile.length() == expectedSize;
    }

    /**
     * Parse the plugin version from {@code plugin.yml}, falling back to {@code 0.0.0}
     * when it is missing or malformed.
     */
    private SemVer parsePluginVersion() {
        String raw = pluginContext.getMeta() == null ? null : pluginContext.getMeta().getVersion();
        try {
            return SemVer.parse(raw);
        } catch (IllegalArgumentException e) {
            loggerService.warning("Invalid plugin version '" + raw + "', treating it as 0.0.0");
            return SemVer.parse("0.0.0");
        }
    }
}
