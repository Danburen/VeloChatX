package org.nitrowater.waterapi.domain.infra.io.database;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Functional interface for handling ResultSet and mapping to an object.
 *
 * @param <T> the return type
 * @since 2.1.0
 * @author Danburen
 */
@FunctionalInterface
public interface ResultSetHandler<T> {
    /**
     * Handle the ResultSet and return a mapped object.
     *
     * @param rs the ResultSet to process
     * @return mapped object
     * @throws SQLException if a database access error occurs
     */
    T handle(ResultSet rs) throws SQLException;
}
