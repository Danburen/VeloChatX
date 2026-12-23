package cn.nitrowater.waterapi.domain.infra.io.database;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * UTC conversion helpers for JDBC {@code TIMESTAMP(3)} columns.
 * <p>
 * Store UTC wall-clock values as {@link LocalDateTime} and read them back the same way, so the
 * persisted value does not depend on the JVM default timezone.
 * </p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public final class JdbcTime {

    private JdbcTime() {
    }

    /**
     * Convert an instant to a UTC value suitable for a {@code TIMESTAMP(3)} parameter.
     *
     * @param instant instant, may be {@code null}
     * @return UTC local date-time, or {@code null}
     */
    public static LocalDateTime toUtc(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    /**
     * Convert a UTC value read from a {@code TIMESTAMP(3)} column back to an instant.
     *
     * @param value UTC local date-time, may be {@code null}
     * @return instant, or {@code null}
     */
    public static Instant fromUtc(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }

    /**
     * Read a nullable {@code TIMESTAMP(3)} column as an instant.
     *
     * @param rs     result set
     * @param column column name
     * @return instant, or {@code null} when the column is SQL NULL
     * @throws SQLException when the column cannot be read
     */
    public static Instant getInstant(ResultSet rs, String column) throws SQLException {
        return fromUtc(rs.getObject(column, LocalDateTime.class));
    }
}
