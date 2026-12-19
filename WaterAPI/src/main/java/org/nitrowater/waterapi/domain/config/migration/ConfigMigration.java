package org.nitrowater.waterapi.domain.config.migration;

import org.nitrowater.waterapi.domain.shared.common.SemVer;

import java.util.Map;

/**
 * A single, ordered, idempotent configuration migration — the config counterpart of the
 * database {@code Migration}. A migration is only applied when its {@link #version()} is greater
 * than the {@code config-version} recorded in the config file, so re-running is safe.
 *
 * @since 2.1.0
 * @author Danburen
 * @see ConfigMigrationManager
 */
public interface ConfigMigration {

    /**
     * The config version this migration upgrades <b>to</b>.
     *
     * @return a strictly increasing SemVer target (e.g. {@code 2.1.0})
     */
    SemVer version();

    /**
     * Transform the parsed config data in place.
     *
     * @param data the mutable, parsed YAML document (nested {@code Map}/{@code List})
     */
    void migrate(Map<String, Object> data);
}
