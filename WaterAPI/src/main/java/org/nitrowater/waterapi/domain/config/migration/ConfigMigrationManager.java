package org.nitrowater.waterapi.domain.config.migration;

import org.nitrowater.waterapi.domain.shared.common.SemVer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Applies {@link ConfigMigration}s in ascending SemVer order, tracking progress with the
 * {@value #VERSION_KEY} key stored inside the config file itself (mirrors the database
 * {@code schema_version} bookkeeping). Migrations are idempotent: only targets greater than the
 * recorded {@code config-version} run.
 *
 * @since 2.1.0
 * @author Danburen
 * @see ConfigMigration
 */
public class ConfigMigrationManager {

    /** Config key holding the highest applied migration version (SemVer string). */
    public static final String VERSION_KEY = "config-version";

    private static final SemVer ZERO = new SemVer(0, 0, 0);

    private final List<ConfigMigration> migrations;

    public ConfigMigrationManager(List<ConfigMigration> migrations) {
        this.migrations = new ArrayList<>(migrations == null ? List.of() : migrations);
        this.migrations.sort(Comparator.comparing(ConfigMigration::version));
    }

    /** The highest known migration target ({@code 0.0.0} when there are none). */
    public SemVer latestVersion() {
        return migrations.isEmpty() ? ZERO : migrations.get(migrations.size() - 1).version();
    }

    /**
     * Read {@code config-version} from the parsed config data.
     *
     * @return the recorded SemVer, or {@code 0.0.0} when absent/unparseable
     */
    public SemVer currentVersion(Map<String, Object> data) {
        if (data == null) {
            return ZERO;
        }
        Object value = data.get(VERSION_KEY);
        if (value == null) {
            return ZERO;
        }
        try {
            return SemVer.parse(value.toString().trim());
        } catch (IllegalArgumentException e) {
            return ZERO;
        }
    }

    /** Migrations that would run for the given data, in order. */
    public List<ConfigMigration> pending(Map<String, Object> data) {
        SemVer current = currentVersion(data);
        List<ConfigMigration> out = new ArrayList<>();
        for (ConfigMigration migration : migrations) {
            if (migration.version().isGreaterThan(current)) {
                out.add(migration);
            }
        }
        return out;
    }

    /** Whether any migration would run for the given data. */
    public boolean hasPending(Map<String, Object> data) {
        SemVer current = currentVersion(data);
        for (ConfigMigration migration : migrations) {
            if (migration.version().isGreaterThan(current)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Apply every pending migration in order, stamping {@code config-version} after each.
     *
     * @param data the mutable config data
     */
    public void migrate(Map<String, Object> data) {
        if (data == null) {
            return;
        }
        SemVer current = currentVersion(data);
        for (ConfigMigration migration : migrations) {
            if (migration.version().isGreaterThan(current)) {
                migration.migrate(data);
                current = migration.version();
                data.put(VERSION_KEY, current.toString());
            }
        }
    }
}
