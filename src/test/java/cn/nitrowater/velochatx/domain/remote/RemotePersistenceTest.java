package cn.nitrowater.velochatx.domain.remote;

import org.junit.jupiter.api.Test;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;

import java.io.File;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredential;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialRepository;
import cn.nitrowater.velochatx.domain.remote.queue.RemoteEventQueue;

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
            repository.save(new RemoteCredential(1, "local-abc", "1234", "hash", secret,
                    instanceId, "my-instance", "", "IDLE", 1_000L, null));

            RemoteCredential stored = new RemoteCredentialRepository(db).find().orElseThrow();
            assertArrayEquals(secret, stored.secretEnc());
            assertEquals(instanceId, stored.instanceId());
            assertEquals("my-instance", stored.displayName());

            String rotated = UUID.randomUUID().toString();
            assertTrue(new RemoteCredentialRepository(db).updateInstanceId(1, rotated, 2_000L));
            assertTrue(new RemoteCredentialRepository(db).updateDisplayName(1, "renamed"));
            new RemoteCredentialRepository(db).updateStatus(1, "CONNECTED");

            RemoteCredential updated = new RemoteCredentialRepository(db).find().orElseThrow();
            assertEquals(rotated, updated.instanceId());
            assertEquals("renamed", updated.displayName());
            assertEquals("CONNECTED", updated.status());
            assertEquals(2_000L, updated.rotatedAt());
            assertEquals(36, rotated.length());
        } finally {
            db.close();
        }
    }

    @Test
    void outboxKeepsResultsUntilAcknowledgedAndDropsOldestWhenFull() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            RemoteEventQueue queue = new RemoteEventQueue(db);
            queue.enqueue(result("cmd-1"));
            queue.enqueue(result("cmd-2"));

            assertEquals(2, queue.count());
            List<RemoteEventQueue.QueuedResult> batch = queue.drain();
            assertEquals(2, batch.size());
            assertEquals("cmd-1", batch.get(0).result().commandId());
            assertEquals("OK", batch.get(0).result().result());

            queue.delete(batch.get(0).id());
            assertEquals(1, queue.count());
            assertEquals("cmd-2", queue.drain().get(0).result().commandId());

            for (int i = 0; i < 5; i++) {
                queue.enqueue(result("cmd-" + i));
            }
            queue.trim(2);
            assertEquals(2, queue.count());
            assertEquals(List.of("cmd-3", "cmd-4"),
                    queue.drain().stream().map(row -> row.result().commandId()).toList());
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

    private static RemoteDto.CommandResultReq result(String commandId) {
        return new RemoteDto.CommandResultReq(commandId, "OK", RemoteJson.object(), null);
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
