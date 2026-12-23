package cn.nitrowater.waterapi.domain.config.application;

import cn.nitrowater.waterapi.domain.config.schema.*;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.config.migration.ConfigMigration;
import cn.nitrowater.waterapi.domain.config.migration.ConfigMigrationManager;
import cn.nitrowater.waterapi.domain.config.migration.MigrationResult;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.kernel.services.PluginMessageService;
import cn.nitrowater.waterapi.domain.kernel.services.meta.ConfigDiffMeta;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.shared.common.KernelMessage;
import cn.nitrowater.waterapi.domain.shared.config.ConfigData;
import cn.nitrowater.waterapi.domain.shared.config.YamlConfigParser;
import cn.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Owns the lifecycle of the plugin's config files: registration, reload, self-update
 * (supplement) and per-file config migrations. The
 * {@link Kernel} orchestrates and delegates here, so
 * file mechanics live in one place.
 *
 * @since 2.1.0
 * @author Danburen
 */
public class ConfigManager {

    private final Storage storage;
    private final LoggerService loggerService;
    private final PluginMessageService pluginMessageService;
    private final Supplier<LocaleConfig> localeConfigSupplier;
    private final List<ConfigService> services = new ArrayList<>();

    /**
     * Fully-qualified config paths whose subtrees are user-owned dynamic collections
     * (e.g. {@code channels.channel-list}). Keys under those paths are excluded from config
     * diffs and self-update, so shipped example entries the user removed are never reported
     * as missing nor re-inserted.
     */
    private final Set<String> dynamicConfigPaths = ConcurrentHashMap.newKeySet();

    /**
     * Item schemas for user-owned dynamic collections, keyed by collection path. Registering a
     * schema also marks the collection as dynamic (skipped in diffs/self-update).
     */
    private final Map<String, ItemSchema> itemSchemas = new ConcurrentHashMap<>();

    /**
     * Per-baseName migration managers. Only registered configs participate in migration
     * checks and {@code config migration}; unregistered files are skipped (no false warnings).
     */
    private final Map<String, ConfigMigrationManager> migrationManagers = new ConcurrentHashMap<>();

    public ConfigManager(Storage storage,
                         LoggerService loggerService,
                         PluginMessageService pluginMessageService,
                         Supplier<LocaleConfig> localeConfigSupplier) {
        this.storage = storage;
        this.loggerService = loggerService;
        this.pluginMessageService = pluginMessageService;
        this.localeConfigSupplier = localeConfigSupplier;
    }

    /**
     * Register fully-qualified config paths whose subtrees are user-owned dynamic collections
     * (e.g. {@code channels.channel-list}, {@code server-display.display}).
     *
     * @param paths dotted config paths (ignored when {@code null})
     */
    public void registerDynamicConfigPaths(Collection<String> paths) {
        if (paths == null) {
            return;
        }
        dynamicConfigPaths.addAll(paths);
    }

    /**
     * @return the registered user-owned dynamic config paths
     */
    public Set<String> getDynamicConfigPaths() {
        return Set.copyOf(dynamicConfigPaths);
    }

    /**
     * Register an item schema for a user-owned dynamic collection (e.g.
     * {@code channels.channel-list}). This also marks the collection as dynamic, so its subtree
     * is skipped by config diffs and self-update.
     *
     * @param collectionPath dotted path of the collection
     * @param schema         item schema (ignored when {@code null})
     */
    public void registerItemSchema(String collectionPath, ItemSchema schema) {
        if (collectionPath == null || collectionPath.isBlank() || schema == null) {
            return;
        }
        itemSchemas.put(collectionPath, schema);
        dynamicConfigPaths.add(collectionPath);
    }

    /**
     * @return the registered item schemas keyed by collection path
     */
    public Map<String, ItemSchema> getItemSchemas() {
        return Map.copyOf(itemSchemas);
    }

    /**
     * Register several item schemas at once, each carrying its own collection key.
     *
     * @param schemas the schemas to register ({@code null} entries are ignored)
     */
    public void registerSchemas(RegisteredSchema... schemas) {
        if (schemas == null) {
            return;
        }
        registerSchemas(Arrays.asList(schemas));
    }

    /**
     * Register several item schemas at once, each carrying its own collection key.
     *
     * @param schemas the schemas to register ({@code null}/empty is ignored)
     */
    public void registerSchemas(Collection<RegisteredSchema> schemas) {
        if (schemas == null) {
            return;
        }
        for (RegisteredSchema schema : schemas) {
            if (schema != null) {
                registerItemSchema(schema.key().getKey(), schema.schema());
            }
        }
    }

    /**
     * Validate the registered item schemas against the loaded config data.
     *
     * @param baseName restrict to a single config file, or {@code null}/{@code all} for every file
     * @return violations, empty when none; never {@code null}
     */
    public List<SchemaViolation> schemaViolations(String baseName) {
        if (itemSchemas.isEmpty()) {
            return List.of();
        }
        boolean all = baseName == null || "all".equalsIgnoreCase(baseName);
        Map<String, Map<String, Object>> configs = new LinkedHashMap<>();
        for (ConfigService service : managed()) {
            if (!all && !baseName.equals(service.getConfigBaseName())) {
                continue;
            }
            ConfigData data = service.getConfigData();
            if (data != null && data.getData() != null) {
                configs.put(service.getConfigBaseName(), data.getData());
            }
        }
        return ConfigSchemaValidator.validate(getItemSchemas(), configs);
    }

    /**
     * Validate the registered item schemas against the loaded config data and log a warning for
     * each violation. Read-only: no config file is modified.
     */
    public void reportSchemaViolations() {
        for (SchemaViolation violation : schemaViolations(null)) {
            String text = pluginMessageService == null
                    ? violation.toString()
                    : pluginMessageService.getPluginMessage(
                            messageKey(violation.type()).getKey(),
                            violation.configName(), violation.collectionPath(),
                            violation.itemName(), violation.keyPath());
            loggerService.warning(text);
        }
    }

    private static KernelMessage messageKey(SchemaViolationType type) {
        return switch (type) {
            case MISSING_KEY -> KernelMessage.CONFIG_SCHEMA_MISSING_KEY;
            case WRONG_TYPE -> KernelMessage.CONFIG_SCHEMA_WRONG_TYPE;
        };
    }

    /**
     * Register a managed config file. Registration order is the reload/update order.
     *
     * @param service the config file service (ignored when {@code null})
     */
    public void register(ConfigService service) {
        if (service != null) {
            services.add(service);
        }
    }

    /**
     * Register several managed config files at once. Registration order is the reload/update order.
     *
     * @param services the config file services ({@code null} entries are ignored)
     */
    public void registerAll(ConfigService... services) {
        if (services == null) {
            return;
        }
        for (ConfigService service : services) {
            register(service);
        }
    }

    /** All managed config files, in registration (reload) order. */
    public List<ConfigService> managed() {
        return List.copyOf(services);
    }

    /**
     * Find a managed config file by base name.
     *
     * @param baseName config file base name, e.g. {@code config}, {@code broadcast}
     * @return the service, or empty when unknown
     */
    public Optional<ConfigService> find(String baseName) {
        if (baseName == null) {
            return Optional.empty();
        }
        return services.stream()
                .filter(service -> baseName.equals(service.getConfigBaseName()))
                .findFirst();
    }

    /**
     * Reload every managed config file.
     *
     * @throws IOException when a file cannot be reloaded
     */
    public void reloadAll() throws IOException {
        for (ConfigService service : managed()) {
            service.reload();
        }
    }

    /**
     * Reload a single config file by base name.
     *
     * @param baseName config file base name
     * @return {@code true} when a matching file was reloaded
     * @throws IOException when the file cannot be reloaded
     */
    public boolean reload(String baseName) throws IOException {
        Optional<ConfigService> target = find(baseName);
        if (target.isEmpty()) {
            return false;
        }
        target.get().reload();
        return true;
    }

    /**
     * Self-update every updatable config file (add missing keys, preserve user values).
     * Pending migrations for each file run <b>first</b> so the order of
     * {@code migrate} vs {@code update} never changes the outcome. One reload per file
     * runs after both steps.
     *
     * @return the diffs applied across all files
     * @throws IOException when a file cannot be read or written
     */
    public ConfigUpdateResult supplementAll() throws IOException {
        List<ConfigDiff> all = new ArrayList<>();
        boolean changed = false;
        for (ConfigService service : managed()) {
            if (service.isSelfUpdatable()) {
                ConfigUpdateResult result = supplement(service);
                all.addAll(result.diffs());
                changed |= result.changed();
            }
        }
        return new ConfigUpdateResult(all, changed);
    }

    /**
     * Self-update a single config file by base name. Pending migrations (if any) run first
     * so shipped example keys cannot shadow a not-yet-applied migration; one reload runs
     * after both steps when anything was written.
     *
     * @param baseName config file base name
     * @return the diffs applied; empty when unknown or not self-updatable
     * @throws IOException when the file cannot be read or written
     */
    public ConfigUpdateResult supplement(String baseName) throws IOException {
        Optional<ConfigService> target = find(baseName);
        return target.isEmpty() ? ConfigUpdateResult.none() : supplement(target.get());
    }

    /** Migration-first supplement for an already-resolved service (avoids a second {@code find}). */
    private ConfigUpdateResult supplement(ConfigService service) throws IOException {
        if (!service.isSelfUpdatable()) {
            return ConfigUpdateResult.none();
        }
        String baseName = service.getConfigBaseName();
        ConfigFileUpdater ymlUpdater = updater(FileExtension.YML);
        ConfigMigrationManager manager = migrationManagers.get(baseName);
        boolean migrated = manager != null && ymlUpdater.migrate(baseName, manager, false).hasChanges();
        ConfigFileUpdater updater = service.getConfigExtension() == FileExtension.YML
                ? ymlUpdater
                : updater(service.getConfigExtension());
        ConfigUpdateResult result = service.supplement(updater);
        boolean changed = migrated || result.changed();
        if (changed) {
            service.reload();
        }
        return new ConfigUpdateResult(result.diffs(), changed);
    }

    /**
     * Key-level diffs between the <b>on-disk</b> config file(s) and the shipped defaults.
     * <p>Read-only: uses the same disk-based source as {@link #supplementAll()}/{@link #supplement},
     * so a {@code diff} report and an {@code update} always agree. The in-memory
     * {@link ConfigService#getConfigData()} is intentionally <b>not</b> used here.</p>
     *
     * @param configServices the config services to diff ({@code null}/empty yields an empty list)
     * @return diffs per config file; never {@code null}
     */
    public List<ConfigDiffMeta> diffOnDisk(List<ConfigService> configServices) {
        List<ConfigDiffMeta> all = new ArrayList<>();
        if (configServices == null) {
            return all;
        }
        for (ConfigService service : configServices) {
            String baseName = service.getConfigBaseName();
            try {
                List<ConfigDiff> diffs = updater(service.getConfigExtension()).diff(baseName);
                all.add(new ConfigDiffMeta(baseName, diffs));
            } catch (IOException e) {
                loggerService.debug("Failed to diff config {0}: {1}", baseName, e.getMessage());
            }
        }
        return all;
    }

    /**
     * Register config migrations for a managed file. Only registered base names participate
     * in the pending-migration check and {@code migrate}.
     *
     * @param baseName   config file base name (ignored when {@code null}/blank)
     * @param migrations ordered migrations (ignored when {@code null}/empty)
     */
    public void registerMigrations(String baseName, List<ConfigMigration> migrations) {
        if (baseName == null || baseName.isBlank() || migrations == null || migrations.isEmpty()) {
            return;
        }
        migrationManagers.put(baseName, new ConfigMigrationManager(migrations));
    }

    /**
     * Run the registered migrations for {@code baseName}: parse, transform, apply a
     * comment-preserving text patch, back up and write, then reload the in-memory config so
     * the change takes effect without a restart. See
     * {@link ConfigFileUpdater#migrate(String, ConfigMigrationManager, boolean)}.
     *
     * @param baseName config base name
     * @param dryRun   when {@code true}, nothing is written and no reload happens
     * @return the migration result; {@code none} when unregistered
     * @throws IOException when the file cannot be read or written
     */
    public MigrationResult migrate(String baseName, boolean dryRun) throws IOException {
        ConfigMigrationManager manager = migrationManagers.get(baseName);
        if (manager == null) {
            return MigrationResult.none(baseName);
        }
        MigrationResult result = updater(FileExtension.YML).migrate(baseName, manager, dryRun);
        if (result.hasChanges() && !dryRun) {
            reload(baseName);
        }
        return result;
    }

    /**
     * Whether a registered migration would still run for {@code baseName} (dry-run check).
     * Unregistered files always return {@code false}.
     *
     * @param baseName config base name
     * @return {@code true} when pending migrations exist; {@code false} on unregistered/IO failure
     */
    public boolean hasPendingMigration(String baseName) {
        if (baseName == null || !migrationManagers.containsKey(baseName)) {
            return false;
        }
        try {
            return migrate(baseName, true).hasChanges();
        } catch (IOException e) {
            if (loggerService != null) {
                loggerService.debug("Pending migration check failed for " + baseName + ": " + e);
            }
            return false;
        }
    }

    /**
     * Run registered migrations for every registered base name.
     *
     * @param dryRun when {@code true}, nothing is written
     * @return results per registered file
     * @throws IOException when a file cannot be read or written
     */
    public List<MigrationResult> migrateAll(boolean dryRun) throws IOException {
        List<MigrationResult> results = new ArrayList<>();
        for (String baseName : migrationManagers.keySet()) {
            results.add(migrate(baseName, dryRun));
        }
        return results;
    }

    public void clear() {
        services.clear();
        dynamicConfigPaths.clear();
        itemSchemas.clear();
        migrationManagers.clear();
    }

    private ConfigFileUpdater updater(FileExtension extension) {
        return new ConfigFileUpdater(
                storage,
                localeConfigSupplier == null ? null : localeConfigSupplier.get(),
                loggerService,
                extension,
                new YamlConfigParser(),
                pluginMessageService,
                Set.copyOf(dynamicConfigPaths)
        );
    }
}
