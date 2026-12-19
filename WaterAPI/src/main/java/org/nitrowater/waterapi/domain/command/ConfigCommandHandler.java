package org.nitrowater.waterapi.domain.command;

import org.nitrowater.waterapi.domain.config.migration.MigrationResult;
import org.nitrowater.waterapi.domain.config.schema.SchemaViolation;
import org.nitrowater.waterapi.domain.config.schema.SchemaViolationType;
import org.nitrowater.waterapi.domain.kernel.Kernel;
import org.nitrowater.waterapi.domain.kernel.services.meta.ConfigDiffMeta;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.spi.CommandHandler;
import org.nitrowater.waterapi.domain.spi.CommandSource;
import org.nitrowater.waterapi.utils.diff.ConfigDiff;
import org.nitrowater.waterapi.utils.diff.DiffType;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Generic, platform-agnostic config command: {@code /<cmd> config <reload|update|diff|migration> [name|all]}.
 * It operates on the kernel's managed config files, so every WaterAPI plugin gets it for free.
 *
 * @since 2.1.0
 * @author Danburen
 */
public class ConfigCommandHandler implements CommandHandler {

    private static final String ALL = "all";

    private final Kernel kernel;

    public ConfigCommandHandler(Kernel kernel) {
        this.kernel = kernel;
    }

    /** {@code /<cmd> config <reload|update|diff|migration> [name|all] [--dry-run]} */
    @Override
    public boolean execute(CommandSource source, String[] args) {
        if (args.length < 2) {
            usage(source);
            return false;
        }
        return switch (args[1].toLowerCase()) {
            case "reload" -> reload(source, args);
            case "update" -> update(source, args);
            case "diff" -> diff(source, args);
            case "migration", "migrate" -> migrate(source, args);
            default -> {
                usage(source);
                yield false;
            }
        };
    }

    /** {@code /<cmd> reload [name|all]} */
    public boolean reload(CommandSource source, String[] args) {
        String target = target(args);
        try {
            if (ALL.equals(target)) {
                kernel.reloadConfigServices();
                message(source, KernelMessage.CONFIG_RELOAD_COMPLETED_MESSAGE);
                return true;
            }
            if (!kernel.reloadConfigService(target)) {
                message(source, KernelMessage.INCORRECT_CONFIG_FILE_MESSAGE);
                return false;
            }
            message(source, KernelMessage.CONFIG_FILE_RELOAD_MESSAGE, target);
            return true;
        } catch (IOException e) {
            kernel.getLoggerService().warning("Failed to reload config '" + target + "': " + e.getMessage());
            message(source, KernelMessage.CONFIG_FILE_RELOAD_ERROR_MESSAGE, target);
            return false;
        }
    }

    /** {@code /<cmd> update [name|all]} */
    public boolean update(CommandSource source, String[] args) {
        String target = target(args);
        try {
            if (ALL.equals(target)) {
                // The updater already diffs before writing; an empty result means "nothing to do".
                List<ConfigDiff> applied = kernel.supplementAllConfigs();
                if (applied.isEmpty()) {
                    message(source, KernelMessage.CONFIG_UPDATE_NONE_MESSAGE);
                } else {
                    message(source, KernelMessage.CONFIG_UPDATE_COMPLETED_MESSAGE, commandLabel());
                }
                return true;
            }
            if (!kernel.hasConfigService(target)) {
                message(source, KernelMessage.INCORRECT_CONFIG_FILE_MESSAGE);
                return false;
            }
            List<ConfigDiff> applied = kernel.supplementConfig(target);
            if (applied.isEmpty()) {
                message(source, KernelMessage.CONFIG_UPDATE_NONE_MESSAGE);
            } else {
                message(source, KernelMessage.CONFIG_FILE_UPDATE_MESSAGE, target, commandLabel());
            }
            return true;
        } catch (IOException e) {
            kernel.getLoggerService().warning("Failed to update config '" + target + "': " + e.getMessage());
            message(source, KernelMessage.CONFIG_FILE_UPDATE_ERROR_MESSAGE, target);
            return false;
        }
    }

    /** {@code /<cmd> diff [name|all]} — read-only difference report (does not touch any file). */
    public boolean diff(CommandSource source, String[] args) {
        String target = target(args);
        if (!ALL.equals(target) && !kernel.hasConfigService(target)) {
            message(source, KernelMessage.INCORRECT_CONFIG_FILE_MESSAGE);
            return false;
        }

        boolean any = false;
        for (ConfigDiffMeta meta : kernel.configDiffs(target)) {
            List<ConfigDiff> diffs = meta.getConfigDiffs().stream()
                    .filter(diff -> diff.getType() != DiffType.EQUAL)
                    .toList();
            if (diffs.isEmpty()) {
                continue;
            }
            any = true;
            message(source, KernelMessage.CONFIG_DIFF_HEADER, meta.getBasename());
            for (ConfigDiff diff : diffs) {
                message(source, keyOf(diff.getType()), diff.getPath());
            }
        }
        // Read-only schema validation of user-owned dynamic collections (channels, broadcasts...).
        List<SchemaViolation> schemaViolations = kernel.schemaViolations(target);
        if (!schemaViolations.isEmpty()) {
            any = true;
            message(source, KernelMessage.CONFIG_SCHEMA_HEADER);
            for (SchemaViolation violation : schemaViolations) {
                message(source, keyOf(violation.type()),
                        violation.configName(), violation.collectionPath(),
                        violation.itemName(), violation.keyPath());
            }
        }
        if (!any) {
            message(source, KernelMessage.CONFIG_DIFF_NONE);
        }
        return true;
    }

    /**
     * {@code /<cmd> config migration [name|all] [--dry-run]} — apply the registered config
     * migrations (legacy keys to the current schema). {@code --dry-run} only previews; a
     * successful write reloads the file.
     */
    public boolean migrate(CommandSource source, String[] args) {
        boolean dryRun = Arrays.stream(args).anyMatch("--dry-run"::equalsIgnoreCase);
        String target = migrationTarget(args);
        if (!ALL.equals(target) && !kernel.hasConfigService(target)) {
            message(source, KernelMessage.INCORRECT_CONFIG_FILE_MESSAGE);
            return false;
        }
        try {
            List<MigrationResult> changed = kernel.migrateConfigs(target, dryRun).stream()
                    .filter(MigrationResult::hasChanges)
                    .toList();
            if (changed.isEmpty()) {
                message(source, KernelMessage.CONFIG_MIGRATE_NONE);
                reportMissingKeys(source, target);
                return true;
            }
            KernelMessage template = dryRun
                    ? KernelMessage.CONFIG_MIGRATE_DRY_RUN
                    : KernelMessage.CONFIG_MIGRATE_APPLIED;
            for (MigrationResult report : changed) {
                message(source, template,
                        report.baseName(), report.fromVersion(), report.toVersion());
            }
            return true;
        } catch (IOException e) {
            kernel.getLoggerService().warning("Failed to migrate config '" + target + "': " + e.getMessage());
            message(source, KernelMessage.CONFIG_MIGRATE_FAILED, e.getMessage());
            return false;
        }
    }

    /** After a no-op migrate, point at {@code config update} when shipped keys are still missing. */
    private void reportMissingKeys(CommandSource source, String target) {
        long missing = kernel.configDiffs(target).stream()
                .flatMap(meta -> meta.getConfigDiffs().stream())
                .filter(diff -> diff.getType() == DiffType.REMOVED)
                .count();
        if (missing > 0) {
            message(source, KernelMessage.CONFIG_MIGRATE_NONE_WITH_MISSING, missing, commandLabel());
        }
    }

    /** Message key per diff type: each carries its own colour and symbol. */
    private static KernelMessage keyOf(DiffType type) {
        return switch (type) {
            case ADDED -> KernelMessage.CONFIG_DIFF_ADDED;
            case REMOVED -> KernelMessage.CONFIG_DIFF_REMOVED;
            default -> KernelMessage.CONFIG_DIFF_CHANGED;
        };
    }

    /** Message key per schema violation type. */
    private static KernelMessage keyOf(SchemaViolationType type) {
        return switch (type) {
            case MISSING_KEY -> KernelMessage.CONFIG_SCHEMA_MISSING_KEY;
            case WRONG_TYPE -> KernelMessage.CONFIG_SCHEMA_WRONG_TYPE;
        };
    }

    private static String target(String[] args) {
        return args.length <= 2 ? ALL : args[2].toLowerCase();
    }

    /** Migration target: the first non-flag token after the action, defaulting to {@code all}. */
    private static String migrationTarget(String[] args) {
        for (int i = 2; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                return arg.toLowerCase();
            }
        }
        return ALL;
    }

    private void usage(CommandSource source) {
        message(source, KernelMessage.CONFIG_COMMAND_USAGE, commandLabel());
    }

    /** Command label used in user-facing hints, e.g. {@code /velochatx}. */
    private String commandLabel() {
        CommandManager commands = kernel.getCommandManager();
        return commands == null ? "" : commands.getCommandLabel();
    }

    private void message(CommandSource source, KernelMessage key, Object... args) {
        source.sendMessage(kernel.getPluginMessageService().getPluginMessage(key.getKey(), args));
    }
}
