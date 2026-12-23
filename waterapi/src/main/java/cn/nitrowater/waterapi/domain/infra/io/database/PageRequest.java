package cn.nitrowater.waterapi.domain.infra.io.database;

/**
 * Simple one-based page request for database queries.
 * <p>
 * Out-of-range values are normalised instead of rejected: {@code page} is clamped to at least 1,
 * and {@code pageSize} is clamped to {@code [1, MAX_PAGE_SIZE]} (non-positive values become
 * {@link #DEFAULT_PAGE_SIZE}). The bounds keep deep offsets and oversized responses predictable.
 * </p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public record PageRequest(int page, int pageSize) {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    public PageRequest {
        page = Math.max(1, page);
        if (pageSize <= 0) {
            pageSize = DEFAULT_PAGE_SIZE;
        } else if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }
    }

    public static PageRequest of(int page, int pageSize) {
        return new PageRequest(page, pageSize);
    }

    public static PageRequest firstPage() {
        return new PageRequest(1, DEFAULT_PAGE_SIZE);
    }

    /** Zero-based row offset ({@code (page - 1) * pageSize}). */
    public long offset() {
        return (long) (page - 1) * pageSize;
    }
}
