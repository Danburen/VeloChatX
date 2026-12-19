package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import org.nitrowater.waterapi.domain.infra.io.database.migration.AbstractMigration;
import org.nitrowater.waterapi.domain.infra.io.database.migration.Migration;
import org.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for the issues found during the WaterAPI refactor review.
 */
class WaterApiRegressionTest {

    private static H2DataBase freshDatabase(String prefix) throws Exception {
        File dbFile = File.createTempFile(prefix, ".db");
        assertTrue(dbFile.delete(), "temp db file should be removable");
        return new H2DataBase(dbFile);
    }

    // ---------- C1: caller-scoped close must not kill the database ----------

    @Test
    void databaseSurvivesCallerScopedClose() throws Exception {
        H2DataBase db = freshDatabase("waterapi-db");
        assertTrue(db.isConnected());

        // Exactly what BaseMapper/MigrationManager do: try-with-resources closes the handle.
        try (Connection ignored = db.getConnection()) {
            // caller-scoped handle
        }

        assertTrue(db.isConnected(), "database must stay usable after a caller closes its handle");

        try (Connection conn = db.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE demo (id INT)");
        }

        db.close();
        assertFalse(db.isConnected(), "closed database must report as disconnected");
    }

    // ---------- C4: migrate() must self-initialize the schema table ----------

    @Test
    void migrateCreatesSchemaTableOnFirstRunAndIsIdempotent() throws Exception {
        H2DataBase db = freshDatabase("waterapi-mig");

        Migration migration = new AbstractMigration("V001", "create demo table") {
            @Override
            public void up(Connection conn) throws SQLException {
                execute(conn, "CREATE TABLE demo (id INT)");
            }
        };
        MigrationManager manager = new MigrationManager(db, List.of(migration));

        // init() is intentionally NOT called by the test: migrate() must handle it.
        assertEquals(1, manager.migrate(), "first run should apply one migration");
        assertEquals(List.of("V001"), manager.getAppliedVersions());
        assertEquals(0, manager.migrate(), "second run must be a no-op");

        db.close();
    }

    // ---------- H3: placeholder casing ----------

    @Test
    void placeholderResolutionPreservesLiteralCasing() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        service.register("server", ctx -> "Lobby");
        service.register("player", ctx -> "Steve");

        String result = service.resolve(
                "Welcome {Server}, {Player}!",
                PlaceholderContext.ofServer("Lobby")
        );

        assertEquals("Welcome Lobby, Steve!", result);
    }

    @Test
    void dynamicPlaceholderResolvesByPatternAndKeepsSurroundingText() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        service.registerDynamic("channel_online", (fullKey, ctx) ->
                fullKey.replace("_channel_online", "") + "=42");

        String result = service.resolve(
                "Online: {login_channel_online} players",
                PlaceholderContext.ofServer("lobby")
        );

        assertEquals("Online: login=42 players", result);
    }

    @Test
    void unresolvedPlaceholdersAreLeftUntouched() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();

        String result = service.resolve(
                "Hello {unknown} world",
                PlaceholderContext.ofServer("lobby")
        );

        assertEquals("Hello {unknown} world", result);
    }

    @Test
    void percentSyntaxIsConvertedAndResolved() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        service.register("player", ctx -> "Alex");

        assertEquals("Hi Alex", service.resolve("Hi %player%", PlaceholderContext.ofServer("lobby")));
    }
}
