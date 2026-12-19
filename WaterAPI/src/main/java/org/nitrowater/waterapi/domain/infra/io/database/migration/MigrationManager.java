package org.nitrowater.waterapi.domain.infra.io.database.migration;

import org.nitrowater.waterapi.domain.infra.io.database.Database;
import org.nitrowater.waterapi.domain.infra.io.database.DatabaseException;

import org.nitrowater.waterapi.domain.logger.LoggerService;

import java.sql.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Manages database migration execution and version tracking.
 * <p>
 * This class is responsible for:
 * <ul>
 *   <li>Creating the schema_version table if it doesn't exist</li>
 *   <li>Tracking which migrations have been applied</li>
 *   <li>Executing pending migrations in order</li>
 *   <li>Preventing duplicate migration execution</li>
 * </ul>
 * </p>
 *
 * <p>Version conflict prevention:</p>
 * <ul>
 *   <li>Each migration must have a unique version number</li>
 *   <li>Migrations are executed in version order</li>
 *   <li>Applied migrations are recorded in schema_version table</li>
 *   <li>Re-executing an already applied migration is a no-op</li>
 * </ul>
 *
 * @since 2.1.0
 * @author Danburen
 * @see Migration
 * @see AbstractMigration
 */
public class MigrationManager {

    private static final String SCHEMA_VERSION_TABLE = "schema_version";

    private final Database database;
    private final List<Migration> migrations;
    private final LoggerService loggerService;

    /**
     * Create a new MigrationManager without a logger; migration progress stays silent.
     *
     * @param database  the database to manage migrations for
     * @param migrations list of migrations to manage (will be sorted by version)
     */
    public MigrationManager(Database database, List<Migration> migrations) {
        this(database, migrations, null);
    }

    /**
     * Create a new MigrationManager.
     *
     * @param database  the database to manage migrations for
     * @param migrations list of migrations to manage (will be sorted by version)
     * @param loggerService logger used for debug-level migration output (may be null)
     */
    public MigrationManager(Database database, List<Migration> migrations, LoggerService loggerService) {
        this.database = database;
        this.migrations = new ArrayList<>(migrations);
        this.migrations.sort(Comparator.comparing(Migration::getVersion));
        this.loggerService = loggerService;
    }

    /**
     * Emit a migration progress message at debug level.
     * <p>Silent when debug mode is disabled, and when no logger is bound.</p>
     */
    private void debug(String message) {
        if (loggerService != null) {
            loggerService.debug(message);
        }
    }

    /**
     * Initialize the migration system.
     * <p>
     * Creates the schema_version table if it doesn't exist.
     * Should be called before {@link #migrate()}.
     * </p>
     */
    public void init() {
        String createTableSQL = """
                CREATE TABLE IF NOT EXISTS %s (
                    version VARCHAR(50) PRIMARY KEY,
                    description VARCHAR(255) NOT NULL,
                    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """.formatted(SCHEMA_VERSION_TABLE);
        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableSQL);
        } catch (SQLException e) {
            throw new DatabaseException("Failed to initialize migration system", e);
        }
    }

    /**
     * Execute all pending migrations.
     * <p>
     * Migrations are executed in version order. Each migration is executed
     * within a transaction. If a migration fails, the transaction is rolled
     * back and a {@link DatabaseException} is thrown.
     * </p>
     *
     * @return the number of migrations executed
     */
    public int migrate() {
        // Ensure the schema_version table exists before querying it.
        init();

        List<String> appliedVersions = getAppliedVersions();
        int executed = 0;

        for (Migration migration : migrations) {
            String version = migration.getVersion();
            if (!appliedVersions.contains(version)) {
                executeMigration(migration);
                appliedVersions.add(version);
                executed++;
            }
        }

        if (executed > 0) {
            debug("Executed %d migration(s)".formatted(executed));
        } else {
            debug("No pending migrations");
        }

        return executed;
    }

    /**
     * Get the current database schema version.
     * <p>
     * Returns the version of the last applied migration, or null if no
     * migrations have been applied.
     * </p>
     *
     * @return current version, or null
     */
    public String getCurrentVersion() {
        String sql = "SELECT version FROM %s ORDER BY version DESC LIMIT 1".formatted(SCHEMA_VERSION_TABLE);
        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getString("version");
            }
            return null;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to get current version", e);
        }
    }

    /**
     * Get list of all applied migration versions.
     *
     * @return list of applied versions
     */
    public List<String> getAppliedVersions() {
        String sql = "SELECT version FROM %s".formatted(SCHEMA_VERSION_TABLE);
        List<String> versions = new ArrayList<>();
        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                versions.add(rs.getString("version"));
            }
            return versions;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to get applied versions", e);
        }
    }

    /**
     * Check if a specific migration has been applied.
     *
     * @param version the version to check
     * @return true if applied, false otherwise
     */
    public boolean isApplied(String version) {
        String sql = "SELECT COUNT(*) FROM %s WHERE version = ?".formatted(SCHEMA_VERSION_TABLE);
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, version);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
                return false;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to check migration status", e);
        }
    }

    /**
     * Get the number of pending migrations.
     *
     * @return number of pending migrations
     */
    public int getPendingCount() {
        List<String> appliedVersions = getAppliedVersions();
        return (int) migrations.stream()
                .filter(m -> !appliedVersions.contains(m.getVersion()))
                .count();
    }

    /**
     * Execute a single migration within a transaction.
     */
    private void executeMigration(Migration migration) {
        String version = migration.getVersion();
        String description = migration.getDescription();

        try (Connection conn = database.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);

                // Execute the migration
                migration.up(conn);

                // Record the migration
                recordMigration(conn, version, description);

                conn.commit();
                debug("Applied migration: %s - %s".formatted(version, description));
            } catch (SQLException e) {
                conn.rollback();
                throw new DatabaseException(
                        "Migration failed: %s - %s".formatted(version, description), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Migration execution failed", e);
        }
    }

    /**
     * Record a migration as applied.
     */
    private void recordMigration(Connection conn, String version, String description) throws SQLException {
        String sql = "INSERT INTO %s (version, description, applied_at) VALUES (?, ?, ?)".formatted(SCHEMA_VERSION_TABLE);
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, version);
            stmt.setString(2, description);
            stmt.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
            stmt.executeUpdate();
        }
    }
}
