package org.nitrowater.waterapi.domain.infra.io.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Utility class for database operations.
 * <p>
 * Provides methods for both DML (Data Manipulation Language) and
 * DDL (Data Definition Language) operations.
 * </p>
 *
 * @since 1.1.0
 * @author Danburen
 */
public final class DatabaseHelper {
    private DatabaseHelper() {}

    /**
     * Execute a SQL statement without parameters.
     *
     * @param conn the connection
     * @param sql  the SQL statement
     */
    public static void execute(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }

    // ======================== DDL Methods ========================
    
    /**
     * Create a table with columns.
     *
     * @param conn    the connection
     * @param table   table name
     * @param columns column definitions
     */
    public static void createTable(Connection conn, String table, String... columns) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS " + table + constructColumnList(columns);
        execute(conn, sql);
    }

    public static void createIndex(Connection conn, String index, String table, String... columns) throws SQLException {
        String sql = "CREATE INDEX IF NOT EXISTS " + index + " ON " + table + constructColumnList(columns);
        execute(conn, sql);
    }

    public static void createUniqueIndex(Connection conn, String index, String table, String... columns) throws SQLException {
        String sql = "CREATE UNIQUE INDEX IF NOT EXISTS " + index + " ON " + table + constructColumnList(columns);
        execute(conn, sql);
    }

    private static String constructColumnList(String... columns) {
        StringBuilder row = new StringBuilder(" (");
        for (int i = 0; i < columns.length; i++) {
            row.append(columns[i]);
            if (i < columns.length - 1) {
                row.append(", ");
            }
        }
        row.append(")");
        return row.toString();
    }

    /**
     * Drop a table if it exists.
     *
     * @param conn  the connection
     * @param table table name
     */
    public static void dropTable(Connection conn, String table) throws SQLException {
        execute(conn, "DROP TABLE IF EXISTS " + table);
    }

    /**
     * Add a column to a table.
     *
     * @param conn   the connection
     * @param table  table name
     * @param column column definition
     */
    public static void addColumn(Connection conn, String table, String column) throws SQLException {
        execute(conn, "ALTER TABLE %s ADD COLUMN %s".formatted(table, column));
    }

    // ======================== DML Methods ========================

    /**
     * Execute SQL with statement setter.
     *
     * @param conn    connection
     * @param sql     sql string
     * @param setter  sql statement setter
     */
    public static void executeSQL(Connection conn, String sql, SQLStatementSetter setter) {
        executeSQL(conn, sql, setter, "");
    }

    /**
     * Execute SQL with statement setter and result handler.
     *
     * @param conn    connection
     * @param sql     sql string
     * @param setter  sql statement setter
     * @param handler result handler
     */
    public static void executeSQL(Connection conn, String sql, SQLStatementSetter setter, SQLResultSetHandler handler) {
        executeSQL(conn, sql, setter, "", handler);
    }

    /**
     * Execute SQL with success and error messages.
     *
     * @param conn           connection to sql
     * @param sql            sql statement
     * @param setter         setter for query
     * @param successMessage success message when query success
     * @param errorMessage   warning message when query throws an error
     */
    public static void executeSQL(Connection conn, String sql, SQLStatementSetter setter, String successMessage, String errorMessage) {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setValue(stmt);
            stmt.executeUpdate();
            System.out.println(successMessage);
        } catch (SQLException e) {
            System.out.println("SQL Error: " + errorMessage + " \nsource: " + e.getMessage());
        }
    }

    /**
     * Execute SQL with result handler.
     *
     * @param conn         connection to sql
     * @param sql          sql statement
     * @param setter       setter for query
     * @param errorMessage warning message when query throws an error
     * @param handler      the result handler for query
     */
    public static void executeSQL(Connection conn, String sql, SQLStatementSetter setter, String errorMessage, SQLResultSetHandler handler) {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setValue(stmt);
            ResultSet rs = stmt.executeQuery();
            handler.handleResultSet(rs);
        } catch (SQLException e) {
            System.out.println("SQL Error: " + errorMessage + " source: " + e.getMessage());
        }
    }

    /**
     * Execute SQL with error message.
     *
     * @param conn         connection to sql
     * @param sql          sql statement
     * @param setter       setter for query
     * @param errorMessage warning message when query throws an error
     */
    public static void executeSQL(Connection conn, String sql, SQLStatementSetter setter, String errorMessage) {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            setter.setValue(stmt);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("SQL Error: " + errorMessage + " \nsource: " + e.getMessage());
        }
    }

    // ======================== Functional Interfaces ========================
    @FunctionalInterface
    public interface SQLStatementSetter {
        void setValue(PreparedStatement stmt) throws SQLException;
    }

    @FunctionalInterface
    public interface SQLResultSetHandler {
        void handleResultSet(ResultSet rs) throws SQLException;
    }
}
