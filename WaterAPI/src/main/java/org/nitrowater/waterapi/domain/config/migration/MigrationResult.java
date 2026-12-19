package org.nitrowater.waterapi.domain.config.migration;

/**
 * Result of a config migration run.
 *
 * @param baseName    config base name
 * @param fromVersion {@code config-version} before
 * @param toVersion   {@code config-version} after
 * @param hadPending  whether any migration was (or would be) applied
 * @since 2.1.0
 * @author Danburen
 */
public record MigrationResult(String baseName, String fromVersion, String toVersion,
                              boolean hadPending) {

    /** An empty result (nothing to do). */
    public static MigrationResult none(String baseName) {
        return new MigrationResult(baseName, "0.0.0", "0.0.0", false);
    }

    /** Whether any migration was (or would be) applied. */
    public boolean hasChanges() {
        return hadPending;
    }
}
