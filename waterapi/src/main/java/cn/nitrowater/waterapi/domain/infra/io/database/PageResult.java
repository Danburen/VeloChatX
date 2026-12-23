package cn.nitrowater.waterapi.domain.infra.io.database;

import java.util.List;

/**
 * One page of query results together with the total row count.
 *
 * @param <T> item type
 * @since 2.2.2
 * @author Danburen
 */
public record PageResult<T>(int page, int pageSize, long total, List<T> items) {

    public PageResult {
        items = items == null ? List.of() : List.copyOf(items);
    }

    /** Total number of pages; 0 when there are no rows. */
    public int totalPages() {
        if (total <= 0) {
            return 0;
        }
        long pages = (total - 1) / pageSize + 1;
        return pages > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) pages;
    }

    public boolean hasNext() {
        return (long) page * pageSize < total;
    }
}
