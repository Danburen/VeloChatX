package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.audit.RemoteAuditLog;

class RemoteAuditLogTest {

    @Test
    void auditLogPersistsToH2AndReloadsTheLatestBoundedEntries() throws Exception {
        H2DataBase db = RemoteTestSupport.auditDatabase();
        try {
            RemoteAuditLog log = new RemoteAuditLog(db);
            log.init();
            for (int i = 0; i < 7; i++) {
                log.record(new RemoteAuditLog.Entry("cmd-" + i, "broadcast",
                        i % 2 == 0 ? "OK" : "ERROR", i == 6 ? "e".repeat(500) : "", i));
            }

            assertEquals(5, log.recent().size());
            assertEquals("cmd-6", log.last().orElseThrow().commandId());
            assertEquals("cmd-2", log.recent().get(0).commandId());
            assertTrue(log.last().orElseThrow().error().length() <= 192);

            RemoteAuditLog reloaded = new RemoteAuditLog(db);
            reloaded.init();
            assertEquals(5, reloaded.recent().size());
            assertEquals("cmd-6", reloaded.last().orElseThrow().commandId());
            assertEquals("cmd-2", reloaded.recent().get(0).commandId());
            assertTrue(reloaded.last().orElseThrow().error().length() <= 192);
        } finally {
            db.close();
        }
    }

    @Test
    void auditEntriesAreAppendedToTheStatusPayload() throws Exception {
        H2DataBase db = RemoteTestSupport.auditDatabase();
        try {
            RemoteAuditLog log = new RemoteAuditLog(db);
            log.init();
            JsonObject empty = RemoteJson.object();
            log.appendTo(empty);
            assertFalse(empty.has("lastCommandResult"));

            log.record(new RemoteAuditLog.Entry("cmd-1", "reload", "ERROR",
                    "permission denied", 123L));

            JsonObject data = RemoteJson.object();
            log.appendTo(data);
            JsonObject last = data.getAsJsonObject("lastCommandResult");
            assertEquals("cmd-1", last.get("id").getAsString());
            assertEquals("reload", last.get("method").getAsString());
            assertEquals("ERROR", last.get("result").getAsString());
            assertEquals("permission denied", last.get("error").getAsString());
            assertEquals(1, data.getAsJsonArray("recentCommandResults").size());
        } finally {
            db.close();
        }
    }
}
