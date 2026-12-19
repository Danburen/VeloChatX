package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.migration.ConfigMigration;
import org.nitrowater.waterapi.domain.config.migration.ConfigMigrationManager;
import org.nitrowater.waterapi.domain.shared.common.SemVer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the SemVer-ordered, idempotent config migration bookkeeping (Flyway-like).
 * Progress is tracked with the {@code config-version} SemVer key.
 */
class ConfigMigrationManagerTest {

    @Test
    void appliesPendingInOrderAndRecordsConfigVersion() {
        Map<String, Object> data = new LinkedHashMap<>();
        ConfigMigrationManager manager = new ConfigMigrationManager(List.of(
                at("2.0.0", d -> d.put("two", true)),
                at("1.0.0", d -> d.put("one", true))));

        assertTrue(manager.hasPending(data));
        manager.migrate(data);

        assertTrue(Boolean.TRUE.equals(data.get("one")));
        assertTrue(Boolean.TRUE.equals(data.get("two")));
        assertEquals("2.0.0", data.get(ConfigMigrationManager.VERSION_KEY));
        assertFalse(manager.hasPending(data));
    }

    @Test
    void skipsAlreadyAppliedVersions() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(ConfigMigrationManager.VERSION_KEY, "1.0.0");
        ConfigMigrationManager manager = new ConfigMigrationManager(List.of(
                at("1.0.0", d -> d.put("shouldNotRun", true)),
                at("3.0.0", d -> d.put("three", true))));

        manager.migrate(data);

        assertFalse(data.containsKey("shouldNotRun"));
        assertTrue(Boolean.TRUE.equals(data.get("three")));
        assertEquals("3.0.0", manager.currentVersion(data).toString());
    }

    @Test
    void missingOrInvalidVersionMeansZero() {
        ConfigMigrationManager manager = new ConfigMigrationManager(List.of(at("1.0.0", d -> { })));
        assertEquals("0.0.0", manager.currentVersion(new LinkedHashMap<>()).toString());
        assertEquals("0.0.0", manager.currentVersion(null).toString());

        Map<String, Object> invalid = new LinkedHashMap<>();
        invalid.put(ConfigMigrationManager.VERSION_KEY, "not-a-version");
        assertEquals("0.0.0", manager.currentVersion(invalid).toString());

        assertEquals("1.0.0", manager.latestVersion().toString());
    }

    @Test
    void doesNotRunWhenConfigVersionAlreadyAtTarget() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(ConfigMigrationManager.VERSION_KEY, "2.1.0");
        ConfigMigrationManager manager = new ConfigMigrationManager(List.of(
                at("2.1.0", d -> d.put("shouldNotRun", true))));

        assertFalse(manager.hasPending(data));
        manager.migrate(data);
        assertFalse(data.containsKey("shouldNotRun"));
    }

    private static ConfigMigration at(String version, Consumer<Map<String, Object>> body) {
        return new ConfigMigration() {
            @Override
            public SemVer version() {
                return SemVer.parse(version);
            }

            @Override
            public void migrate(Map<String, Object> data) {
                body.accept(data);
            }
        };
    }
}
