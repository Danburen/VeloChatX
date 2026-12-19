package org.nitrowater.waterapi.domain.infra.io.database.migration;

import org.nitrowater.waterapi.domain.infra.io.database.DatabaseHelper;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Abstract base class for database migrations.
 * <p>
 * Provides convenience methods that delegate to {@link DatabaseHelper}.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see Migration
 * @see MigrationManager
 * @see DatabaseHelper
 */
public abstract class AbstractMigration implements Migration {

    private final String version;
    private final String description;

    protected AbstractMigration(String version, String description) {
        this.version = version;
        this.description = description;
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public String getDescription() {
        return description;
    }

    protected void execute(Connection conn, String sql) throws SQLException {
        DatabaseHelper.execute(conn, sql);
    }

    protected void createTable(Connection conn, String table, String... columns) throws SQLException {
        DatabaseHelper.createTable(conn, table, columns);
    }

    protected void createIndex(Connection conn, String index, String table, String... columns) throws SQLException {
        DatabaseHelper.createIndex(conn, index, table, columns);
    }

    protected void createUniqueIndex(Connection conn, String index, String table, String... columns) throws SQLException {
        DatabaseHelper.createUniqueIndex(conn, index, table, columns);
    }

    protected void dropTable(Connection conn, String table) throws SQLException {
        DatabaseHelper.dropTable(conn, table);
    }

    protected void addColumn(Connection conn, String table, String column) throws SQLException {
        DatabaseHelper.addColumn(conn, table, column);
    }
}
