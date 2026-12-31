package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.waterapi.utils.JsonUtil;
import org.junit.jupiter.api.Test;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;

import java.io.File;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteConnectionStatus;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredential;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialRepository;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.velochatx.domain.remote.queue.JdbcRemoteResultOutbox;
import cn.nitrowater.velochatx.domain.remote.queue.RemoteResultOutbox;

/** H2 round-trip for V003: credential row, UUID persistence and the result outbox. */
class RemotePersistenceTest {

    @Test
    void credentialAndInstanceIdSurviveRepositoryRecreation() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            RemoteCredentialRepository repository = new RemoteCredentialRepository(db);
            assertTrue(repository.find().isEmpty());

            String instanceId = UUID.randomUUID().toString();
            byte[] secret = new byte[]{1, 2, 3, 4};
            Instant createdAt = Instant.ofEpochMilli(1_000L);
            Instant rotatedAt = Instant.ofEpochMilli(2_000L);
            repository.save(new RemoteCredential(1, "local-abc", "1234", "hash", secret,
                    instanceId, "my-instance", "", RemoteConnectionStatus.IDLE, createdAt, null));

            RemoteCredential stored = new RemoteCredentialRepository(db).find().orElseThrow();
            assertArrayEquals(secret, stored.secretEnc());
            assertEquals(instanceId, stored.instanceId());
            assertEquals("my-instance", stored.displayName());
            assertEquals(RemoteConnectionStatus.IDLE, stored.status());
            assertEquals(createdAt, stored.createdAt());
            assertNull(stored.rotatedAt());

            String rotated = UUID.randomUUID().toString();
            assertTrue(new RemoteCredentialRepository(db).updateInstanceId(1, rotated, rotatedAt));
            assertTrue(new RemoteCredentialRepository(db).updateDisplayName(1, "renamed"));
            new RemoteCredentialRepository(db).updateStatus(1, RemoteConnectionStatus.CONNECTED);

            RemoteCredential updated = new RemoteCredentialRepository(db).find().orElseThrow();
            assertEquals(rotated, updated.instanceId());
            assertEquals("renamed", updated.displayName());
            assertEquals(RemoteConnectionStatus.CONNECTED, updated.status());
            assertEquals(createdAt, updated.createdAt());
            assertEquals(rotatedAt, updated.rotatedAt());
            assertEquals(36, rotated.length());
        } finally {
            db.close();
        }
    }

    @Test
    void outboxKeepsResultsUntilAcknowledgedAndDropsOldestWhenFull() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            JdbcRemoteResultOutbox queue = new JdbcRemoteResultOutbox(db);
            queue.enqueue("cmd-1", result());
            queue.enqueue("cmd-2", result());

            assertEquals(2, queue.count());
            List<RemoteResultOutbox.QueuedResult> batch = queue.drain();
            assertEquals(2, batch.size());
            assertEquals("cmd-1", batch.get(0).commandId());
            assertEquals("OK", batch.get(0).result().status());

            queue.delete(batch.get(0).id());
            assertEquals(1, queue.count());
            assertEquals("cmd-2", queue.drain().get(0).commandId());

            for (int i = 0; i < 5; i++) {
                queue.enqueue("cmd-" + i, result());
            }
            queue.trim(2);
            assertEquals(2, queue.count());
            assertEquals(List.of("cmd-3", "cmd-4"),
                    queue.drain().stream().map(row -> row.commandId()).toList());
        } finally {
            db.close();
        }
    }

    @Test
    void migrationIsIdempotentAndDoesNotCreateAuditTable() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            MigrationManager manager = new MigrationManager(db,
                    List.of(new V001__CreatePlayerTables(),
                            new V003__CreateRemoteTables()));
            assertDoesNotThrow(manager::migrate);
            assertTrue(new RemoteCredentialRepository(db).find().isEmpty());
            assertFalse(tableExists(db, "remote_audit_log"));
        } finally {
            db.close();
        }
    }

    @Test
    void v003UsesTimestamp3AndTinyintEnumColumns() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            assertColumnType(db, "REMOTE_CREDENTIAL", "STATUS", "TINYINT", null);
            assertColumnType(db, "REMOTE_CREDENTIAL", "CREATED_AT", "TIMESTAMP", 3);
            assertColumnType(db, "REMOTE_CREDENTIAL", "ROTATED_AT", "TIMESTAMP", 3);
            assertColumnType(db, "REMOTE_EVENT_QUEUE", "CREATED_AT", "TIMESTAMP", 3);
            assertColumnType(db, "PLAYER_BAN", "EXPIRES_AT", "TIMESTAMP", 3);
        } finally {
            db.close();
        }
    }

    @Test
    void unknownStatusCodeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> RemoteConnectionStatus.fromCode(99));
        assertEquals(RemoteConnectionStatus.CONNECTED, RemoteConnectionStatus.fromCode(1));
    }

    private static void assertColumnType(H2DataBase db, String table, String column,
                                         String expectedType, Integer expectedPrecision) throws Exception {
        try (var conn = db.getConnection();
             var stmt = conn.prepareStatement(
                     "SELECT DATA_TYPE, DATETIME_PRECISION FROM INFORMATION_SCHEMA.COLUMNS "
                             + "WHERE TABLE_NAME = ? AND COLUMN_NAME = ?")) {
            stmt.setString(1, table);
            stmt.setString(2, column);
            try (var rs = stmt.executeQuery()) {
                assertTrue(rs.next(), "missing column " + table + "." + column);
                assertEquals(expectedType, rs.getString("DATA_TYPE"));
                if (expectedPrecision != null) {
                    assertEquals(expectedPrecision, rs.getInt("DATETIME_PRECISION"));
                }
            }
        }
    }

    private static RemoteDto.CommandResultReq result() {
        return new RemoteDto.CommandResultReq("OK", null, JsonUtil.object());
    }

    private static H2DataBase freshDatabase() throws Exception {
        File dbFile = File.createTempFile("velochatx-remote-test", ".db");
        assertTrue(dbFile.delete());
        H2DataBase db = new H2DataBase(dbFile);
        new MigrationManager(db,
                List.of(new V001__CreatePlayerTables(),
                        new V003__CreateRemoteTables())).migrate();
        return db;
    }

    private static boolean tableExists(H2DataBase db, String table) throws Exception {
        try (var conn = db.getConnection();
             var stmt = conn.prepareStatement(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = ?")) {
            stmt.setString(1, table.toUpperCase(java.util.Locale.ROOT));
            try (var rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}
