package org.nitrowater.waterapi.domain.infra.io.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Abstract base mapper providing template methods for database operations.
 * Subclasses only need to implement entity-specific logic.
 *
 * @param <T>  entity type
 * @param <ID> identifier type
 * @since 2.1.0
 * @author Danburen
 */
public abstract class BaseMapper<T, ID> implements Mapper<T, ID> {

    protected final Database database;

    protected BaseMapper(Database database) {
        this.database = database;
    }

    /**
     * Execute a query and map the result using a handler.
     *
     * @param sql     the SQL query
     * @param params  query parameters (can be null)
     * @param handler result set handler
     * @return mapped result
     */
    protected <R> R executeQuery(String sql, Object[] params, ResultSetHandler<R> handler) {
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setParameters(stmt, params);
            try (ResultSet rs = stmt.executeQuery()) {
                return handler.handle(rs);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Query failed: " + sql, e);
        }
    }

    /**
     * Execute an update/insert/delete statement.
     *
     * @param sql    the SQL statement
     * @param params statement parameters (can be null)
     */
    protected void executeUpdate(String sql, Object[] params) {
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setParameters(stmt, params);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Update failed: " + sql, e);
        }
    }

    /**
     * Execute an update and return the number of affected rows.
     *
     * @param sql    the SQL statement
     * @param params statement parameters (can be null)
     * @return affected row count
     */
    protected int executeUpdateWithCount(String sql, Object[] params) {
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            setParameters(stmt, params);
            return stmt.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Update failed: " + sql, e);
        }
    }

    /**
     * Execute a batch update.
     *
     * @param sql        the SQL statement
     * @param batchParams list of parameter arrays for each batch
     */
    protected void executeBatch(String sql, Object[][] batchParams) {
        try (Connection conn = database.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                for (Object[] params : batchParams) {
                    setParameters(stmt, params);
                    stmt.addBatch();
                }
                stmt.executeBatch();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Batch update failed: " + sql, e);
        }
    }

    /**
     * Set parameters on a PreparedStatement.
     *
     * @param stmt   the prepared statement
     * @param params the parameters to set (can be null)
     */
    protected void setParameters(PreparedStatement stmt, Object[] params) throws SQLException {
        if (params == null) return;
        for (int i = 0; i < params.length; i++) {
            Object param = params[i];
            if (param == null) {
                stmt.setObject(i + 1, null);
            } else if (param instanceof String) {
                stmt.setString(i + 1, (String) param);
            } else if (param instanceof Integer) {
                stmt.setInt(i + 1, (Integer) param);
            } else if (param instanceof Long) {
                stmt.setLong(i + 1, (Long) param);
            } else if (param instanceof Double) {
                stmt.setDouble(i + 1, (Double) param);
            } else if (param instanceof Float) {
                stmt.setFloat(i + 1, (Float) param);
            } else if (param instanceof Boolean) {
                stmt.setBoolean(i + 1, (Boolean) param);
            } else if (param instanceof java.sql.Timestamp) {
                stmt.setTimestamp(i + 1, (java.sql.Timestamp) param);
            } else if (param instanceof java.sql.Date) {
                stmt.setDate(i + 1, (java.sql.Date) param);
            } else if (param instanceof java.util.Date) {
                stmt.setTimestamp(i + 1, new java.sql.Timestamp(((java.util.Date) param).getTime()));
            } else if (param instanceof byte[]) {
                stmt.setBytes(i + 1, (byte[]) param);
            } else {
                stmt.setObject(i + 1, param);
            }
        }
    }

    /**
     * Create the table for this mapper. Override to provide DDL.
     */
    protected void createTable() {
        // Default: do nothing. Override in subclass.
    }
}
