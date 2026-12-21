package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.broadcast.BroadcastServiceImpl;
import cn.nitrowater.velochatx.domain.channel.ChannelServiceImpl;
import cn.nitrowater.velochatx.domain.server.ServerServiceImpl;
import cn.nitrowater.velochatx.domain.shared.DiagnosticsService;
import cn.nitrowater.velochatx.domain.shared.VeloChatXOperations;
import cn.nitrowater.velochatx.testsupport.FakeColoredMessageSender;
import cn.nitrowater.velochatx.testsupport.FakeLoggerService;
import cn.nitrowater.velochatx.testsupport.FakeSchedulerService;
import cn.nitrowater.velochatx.testsupport.FakeWProxyServer;
import cn.nitrowater.velochatx.testsupport.TestConfigs;
import cn.nitrowater.velochatx.testsupport.TestPlayers;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.audit.RemoteAuditLog;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteRpcServiceImpl;

class RemoteRpcServiceImplTest {

    private FakeWProxyServer proxy;
    private FakeColoredMessageSender sender;
    private AtomicBoolean reloaded;
    private RemoteAuditLog audit;
    private RemoteRpcServiceImpl actions;
    private H2DataBase auditDb;

    @BeforeEach
    void setUp() throws Exception {
        proxy = new FakeWProxyServer();
        proxy.registerServer("lobby");
        proxy.registerServer("survival");
        TestPlayers.online(proxy, "Alice", "lobby");
        TestPlayers.online(proxy, "Bob", "lobby");

        Config main = TestConfigs.config(
                "server.display-enable", true,
                "server.list.lobby.display", "[Lobby]",
                "server.list.lobby.channels", List.of("login"),
                "server.list.phantom.display", "[Phantom]",
                "channels.global", false,
                "channels.channel-list.login.display", "[Login]");
        Config broadcast = TestConfigs.config("global.enable", false, "locale.enable", false);

        ServerServiceImpl servers = new ServerServiceImpl(main, proxy);
        servers.init();
        ChannelServiceImpl channels = new ChannelServiceImpl(main, servers);
        channels.init();
        PlaceholderServiceImpl placeholders = new PlaceholderServiceImpl();
        sender = new FakeColoredMessageSender();
        BroadcastServiceImpl broadcasts = new BroadcastServiceImpl(
                null, null, servers, channels, proxy, placeholders,
                new PlayerActionService(sender, placeholders), new FakeSchedulerService(), new FakeLoggerService());
        broadcasts.updateConfig(broadcast);
        DiagnosticsService diagnostics = new DiagnosticsService(servers, channels, broadcasts, null);
        reloaded = new AtomicBoolean();
        VeloChatXOperations operations = new VeloChatXOperations(
                diagnostics, channels, proxy, new PlayerActionService(sender, placeholders),
                () -> reloaded.set(true));
        auditDb = RemoteTestSupport.auditDatabase();
        audit = new RemoteAuditLog(auditDb);
        audit.init();
        actions = new RemoteRpcServiceImpl(operations, new ImmediateScheduler(), "2.1.1", audit);
    }

    @AfterEach
    void tearDown() {
        if (auditDb != null) {
            auditDb.close();
        }
    }

    @Test
    void statusReportsProtocolVersionCapabilitiesBindingSummaryAndAudit() throws Exception {
        audit.record(new RemoteAuditLog.Entry("cmd-1", "reload", "ERROR", "denied", 1L));

        JsonObject data = actions.execute("status", RemoteJson.object());

        assertEquals("RUNNING", data.get("state").getAsString());
        assertEquals(2, data.get("onlinePlayers").getAsInt());
        assertEquals(1, data.get("servers").getAsInt());
        assertEquals(1, data.get("offlineServers").getAsInt());
        assertEquals(2, data.get("declaredServers").getAsInt());
        assertEquals(2, data.get("registeredServers").getAsInt());
        assertEquals(1, data.get("unboundServers").getAsInt());
        assertEquals(1, data.get("channels").getAsInt());
        assertEquals(RemoteDefaults.PROTOCOL_VERSION, data.get("protocolVersion").getAsInt());
        assertEquals("2.1.1", data.get("pluginVersion").getAsString());
        assertFalse(data.has("mode"));
        assertTrue(data.get("bindingIssues").getAsInt() >= 1);
        JsonArray capabilities = data.getAsJsonArray("capabilities");
        assertEquals(5, capabilities.size());
        assertFalse(capability(capabilities, "status").get("requiresConfirmation").getAsBoolean());
        assertFalse(capability(capabilities, "queryAuditLog").get("requiresConfirmation").getAsBoolean());
        assertTrue(capability(capabilities, "reload").get("requiresConfirmation").getAsBoolean());
        assertEquals("cmd-1", data.getAsJsonObject("lastCommandResult").get("id").getAsString());
        assertEquals(1, data.getAsJsonArray("recentCommandResults").size());
    }

    @Test
    void explicitRpcMethodsRunWithoutLocalPermissionTiers() throws Exception {
        JsonObject broadcast = actions.execute("broadcast", withMessage("hello"));
        assertTrue(broadcast.get("sent").getAsBoolean());
        assertEquals(List.of("hello"), sender.allBroadcasts);

        JsonObject reload = actions.execute("reload", RemoteJson.object());
        assertTrue(reload.get("reloaded").getAsBoolean());
        assertTrue(reloaded.get());
    }

    @Test
    void onlinePlayersReturnsCountAndNames() throws Exception {
        JsonObject data = actions.execute("onlinePlayers", RemoteJson.object());

        assertEquals(2, data.get("count").getAsInt());
        assertEquals(2, data.getAsJsonArray("playerNames").size());
        assertTrue(data.get("names").getAsString().contains("Alice"));
    }

    @Test
    void queryAuditLogPagesPersistedRowsNewestFirst() throws Exception {
        for (int i = 0; i < 25; i++) {
            audit.record(new RemoteAuditLog.Entry("cmd-" + i, "status", "OK", "", i));
        }
        JsonObject params = RemoteJson.object();
        params.addProperty("page", 1);
        params.addProperty("pageSize", 10);

        JsonObject first = actions.execute("queryAuditLog", params);

        assertEquals(1, first.get("page").getAsInt());
        assertEquals(10, first.get("pageSize").getAsInt());
        assertEquals(25, first.get("total").getAsInt());
        assertEquals(3, first.get("totalPages").getAsInt());
        assertEquals(10, first.get("returned").getAsInt());
        assertFalse(first.has("truncated"));
        JsonArray items = first.getAsJsonArray("items");
        assertEquals(10, items.size());
        assertEquals("cmd-24", items.get(0).getAsJsonObject().get("id").getAsString());
        assertEquals("cmd-15", items.get(9).getAsJsonObject().get("id").getAsString());

        params.addProperty("page", 3);
        JsonObject third = actions.execute("queryAuditLog", params);
        assertEquals(5, third.get("returned").getAsInt());
        assertEquals("cmd-4", third.getAsJsonArray("items").get(0).getAsJsonObject().get("id").getAsString());
    }

    @Test
    void queryAuditLogClampsParametersAndFitsTheOutboxBudget() throws Exception {
        for (int i = 0; i < 25; i++) {
            audit.record(new RemoteAuditLog.Entry("cmd-\"quoted-" + i + "\"", "queryAuditLog",
                    "ERROR", "\"".repeat(192), i));
        }
        JsonObject params = RemoteJson.object();
        params.addProperty("page", -5);
        params.addProperty("pageSize", 999);

        JsonObject data = actions.execute("queryAuditLog", params);

        assertEquals(1, data.get("page").getAsInt());
        assertEquals(RemoteDefaults.AUDIT_PAGE_SIZE_MAX, data.get("pageSize").getAsInt());
        assertTrue(RemoteJson.write(data).getBytes(StandardCharsets.UTF_8).length
                <= RemoteDefaults.AUDIT_RESPONSE_LIMIT_BYTES);
        assertEquals(data.getAsJsonArray("items").size(), data.get("returned").getAsInt());
        assertTrue(data.get("truncated").getAsBoolean());
    }

    @Test
    void unknownAndBlankBroadcastAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> actions.execute("execute", RemoteJson.object()));
        assertThrows(IllegalArgumentException.class,
                () -> actions.execute("broadcast", withMessage("   ")));
        assertTrue(sender.allBroadcasts.isEmpty());
    }

    private static JsonObject capability(JsonArray capabilities, String method) {
        for (var item : capabilities) {
            JsonObject json = item.getAsJsonObject();
            if (method.equals(json.get("method").getAsString())) {
                return json;
            }
        }
        fail("missing capability " + method);
        return RemoteJson.object();
    }

    private static JsonObject withMessage(String message) {
        JsonObject params = RemoteJson.object();
        params.addProperty("message", message);
        return params;
    }

    /** Runs scheduled main-thread work inline so RPC calls are deterministic in tests. */
    private static final class ImmediateScheduler implements SchedulerService {
        @Override
        public TaskHandle schedule(Runnable task, long delay, TimeUnit timeUnit) {
            task.run();
            return new CompletedTask();
        }

        @Override
        public TaskHandle scheduleAtFixedRate(Runnable task, long delay, long period, TimeUnit timeUnit) {
            return new CompletedTask();
        }

        @Override
        public void cancelAll() {
        }

        private static final class CompletedTask implements TaskHandle {
            @Override
            public boolean cancel() {
                return false;
            }

            @Override
            public boolean isCancelled() {
                return true;
            }
        }
    }
}
