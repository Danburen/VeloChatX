package org.nitrowater.waterapi.domain.infra.io.database;

import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.sql.Connection;

/**
 * An interface that represent databse basic operations including connection establishment,
 * query execution, and transaction management.
 */
public interface Database {
    /**
     * Get available connection
     *
     * @return  {@link Connection} connection instance, null if connection is not established yet
     */
    Connection getConnection();

    /**
     * Connect to a db with dist file
     * @param dbFile    {@link File} db file
     * @return  {@link Connection} connection instance
     * @throws DatabaseException if connection cannot be established
     */
    Connection connectToDatabase(File dbFile) throws DatabaseException;

    /**
     * Close current connection to db engine
     */
    void close();

    /**
     * Whether connection is established and not break by accident
     *
     * @return  {@code true} if connection is established, {@code false} otherwise
     */
    boolean isConnected();
}
