package org.nitrowater.waterapi.domain.infra.io.database;

import java.io.File;
import java.sql.*;

/**
 * A class to create H2DataBase connection
 * @since 1.1.0
 * @author Danburen
 */
public class H2DataBase implements Database {

    private static final String USER = "sa";
    private static final String PASSWORD = "";

    private volatile String url;
    private volatile boolean closed = false;

    public H2DataBase(File dbFile) throws DatabaseException {
        this.url = buildUrl(dbFile);
        // Validate driver availability and connectivity eagerly.
        try (Connection ignored = open()) {
            // connection is closed immediately; this only verifies the database is reachable
        } catch (SQLException e) {
            throw new DatabaseException("Failed to connect to the database: " + e.getMessage(), e);
        }
    }

    @Override
    public Connection connectToDatabase(File dbFile) throws DatabaseException {
        this.url = buildUrl(dbFile);
        this.closed = false;
        try {
            return open();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to connect to the database: " + e.getMessage(), e);
        }
    }

    /**
     * Open a new connection to the database.
     * <p>
     * A fresh connection is returned on every call so that callers using
     * try-with-resources (as {@code BaseMapper} and {@code MigrationManager} do)
     * only close their own handle and never invalidate the database for others.
     * </p>
     */
    @Override
    public Connection getConnection() {
        if (closed) {
            throw new DatabaseException("Database has already been closed");
        }
        try {
            return open();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to open a database connection: " + e.getMessage(), e);
        }
    }

    @Override
    public void close() {
        this.closed = true;
    }

    @Override
    public boolean isConnected() {
        if (closed) {
            return false;
        }
        try (Connection conn = open()) {
            return conn.isValid(1);
        } catch (Exception e) {
            return false;
        }
    }

    private Connection open() throws SQLException {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            throw new DatabaseException("Failed to load the JDBC driver: " + e.getMessage(), e);
        }
        return DriverManager.getConnection(url, USER, PASSWORD);
    }

    private static String buildUrl(File dbFile) {
        return "jdbc:h2:file:" + dbFile.getAbsolutePath();
    }
}
