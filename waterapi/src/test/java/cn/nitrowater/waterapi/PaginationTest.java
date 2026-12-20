package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.PageRequest;
import cn.nitrowater.waterapi.domain.infra.io.database.PageResult;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Guards the simple LIMIT/OFFSET pagination helper against H2. */
class PaginationTest {

    @Test
    void pageRequestClampsInvalidValuesAndComputesOffset() {
        PageRequest defaults = new PageRequest(0, 0);
        assertEquals(1, defaults.page());
        assertEquals(PageRequest.DEFAULT_PAGE_SIZE, defaults.pageSize());
        assertEquals(0L, defaults.offset());

        PageRequest capped = PageRequest.of(3, 999);
        assertEquals(3, capped.page());
        assertEquals(PageRequest.MAX_PAGE_SIZE, capped.pageSize());
        assertEquals(200L, capped.offset());

        PageRequest negativeSize = PageRequest.of(2, -5);
        assertEquals(PageRequest.DEFAULT_PAGE_SIZE, negativeSize.pageSize());
    }

    @Test
    void executePageReturnsMetadataAndOrderedItemsAcrossPages() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            try (Connection conn = db.getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE test_row (id INT PRIMARY KEY, name VARCHAR(32) NOT NULL)");
            }
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("INSERT INTO test_row (id, name) VALUES (?, ?)")) {
                for (int i = 1; i <= 25; i++) {
                    stmt.setInt(1, i);
                    stmt.setString(2, "row-" + i);
                    stmt.addBatch();
                }
                stmt.executeBatch();
            }

            RowMapper mapper = new RowMapper(db);

            PageResult<Row> first = mapper.page(PageRequest.of(1, 10));
            assertEquals(1, first.page());
            assertEquals(10, first.pageSize());
            assertEquals(25L, first.total());
            assertEquals(3, first.totalPages());
            assertTrue(first.hasNext());
            assertEquals(10, first.items().size());
            assertEquals(25, first.items().get(0).id());
            assertEquals(16, first.items().get(9).id());

            PageResult<Row> last = mapper.page(PageRequest.of(3, 10));
            assertEquals(5, last.items().size());
            assertEquals(5, last.items().get(0).id());
            assertEquals(1, last.items().get(4).id());
            assertFalse(last.hasNext());

            PageResult<Row> beyond = mapper.page(PageRequest.of(4, 10));
            assertEquals(25L, beyond.total());
            assertTrue(beyond.items().isEmpty());
            assertFalse(beyond.hasNext());
        } finally {
            db.close();
        }
    }

    @Test
    void executePageKeepsBaseParametersBeforeLimitAndOffset() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            try (Connection conn = db.getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE test_row (id INT PRIMARY KEY, name VARCHAR(32) NOT NULL)");
                for (int i = 1; i <= 5; i++) {
                    stmt.execute("INSERT INTO test_row (id, name) VALUES (" + i + ", 'row-" + i + "')");
                }
            }
            RowMapper mapper = new RowMapper(db);
            PageResult<Row> page = mapper.pageFrom(PageRequest.of(2, 2), 2);

            assertEquals(4L, page.total());
            assertEquals(2, page.totalPages());
            assertEquals(2, page.items().size());
            assertEquals(3, page.items().get(0).id());
            assertEquals(2, page.items().get(1).id());
        } finally {
            db.close();
        }
    }

    private static H2DataBase freshDatabase() throws Exception {
        File dbFile = File.createTempFile("waterapi-page-test", ".db");
        Files.deleteIfExists(dbFile.toPath());
        return new H2DataBase(dbFile);
    }

    private record Row(int id, String name) {
    }

    private static final class RowMapper extends BaseMapper<Row, Integer> {
        RowMapper(Database database) {
            super(database);
        }

        @Override
        public Optional<Row> findById(Integer id) {
            return Optional.empty();
        }

        @Override
        public int insert(Row entity) {
            return 0;
        }

        @Override
        public int update(Row entity) {
            return 0;
        }

        @Override
        public int delete(Integer id) {
            return 0;
        }

        PageResult<Row> page(PageRequest request) {
            return executePage("SELECT COUNT(*) FROM test_row", new Object[0],
                    "SELECT id, name FROM test_row ORDER BY id DESC", new Object[0],
                    request, rs -> {
                        List<Row> rows = new ArrayList<>();
                        while (rs.next()) {
                            rows.add(new Row(rs.getInt("id"), rs.getString("name")));
                        }
                        return rows;
                    });
        }

        PageResult<Row> pageFrom(PageRequest request, int minId) {
            return executePage("SELECT COUNT(*) FROM test_row WHERE id >= ?", new Object[]{minId},
                    "SELECT id, name FROM test_row WHERE id >= ? ORDER BY id DESC", new Object[]{minId},
                    request, rs -> {
                        List<Row> rows = new ArrayList<>();
                        while (rs.next()) {
                            rows.add(new Row(rs.getInt("id"), rs.getString("name")));
                        }
                        return rows;
                    });
        }
    }
}
