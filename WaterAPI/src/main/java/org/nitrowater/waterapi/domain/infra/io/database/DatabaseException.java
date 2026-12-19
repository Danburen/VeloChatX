package org.nitrowater.waterapi.domain.infra.io.database;

/**
 * Runtime exception for database operations.
 *
 * @since 2.1.0
 * @author Danburen
 */
public class DatabaseException extends RuntimeException {

    public DatabaseException(String message) {
        super(message);
    }

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }

    public DatabaseException(Throwable cause) {
        super(cause);
    }
}
