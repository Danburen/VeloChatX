package org.nitrowater.waterapi.domain.infra.io.database.migration;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Database migration interface.
 * <p>
 * Each migration represents a single, atomic change to the database schema.
 * Migrations are executed in order based on their version number.
 * </p>
 *
 * <p>Example implementation:</p>
 * <pre>{@code
 * public class V001__CreatePlayerTable extends AbstractMigration {
 *     public V001__CreatePlayerTable() {
 *         super("001", "Create player tables");
 *     }
 *
 *     @Override
 *     public void up(Connection conn) throws SQLException {
 *         try (Statement stmt = conn.createStatement()) {
 *             stmt.execute("CREATE TABLE IF NOT EXISTS player (...)");
 *         }
 *     }
 * }
 * }</pre>
 *
 * @since 2.1.0
 * @author Danburen
 * @see MigrationManager
 * @see AbstractMigration
 */
public interface Migration {

    /**
     * Get the migration version identifier.
     * <p>
     * Version must be unique across all migrations and follow a sortable format
     * (e.g., "001", "002", "003" or "1.0.0", "1.1.0").
     * </p>
     *
     * @return version string
     */
    String getVersion();

    /**
     * Get a human-readable description of this migration.
     *
     * @return migration description
     */
    String getDescription();

    /**
     * Execute the migration.
     * <p>
     * This method should create/modify tables, indexes, or other database objects.
     * The connection is managed by {@link MigrationManager} and will be committed
     * after successful execution.
     * </p>
     *
     * @param conn the database connection to use
     * @throws SQLException if the migration fails
     */
    void up(Connection conn) throws SQLException;
}
