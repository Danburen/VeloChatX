package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.audit.RemoteAuditLog;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;

class RemoteClientTest {

    @Test
    void heartbeatAfter409UsesTheRotatedInstanceId() throws Exception {
        boolean[] first = {true};
        Harness h = harness(Map.of(), path -> {
            if (path.equals("/heartbeat") && first[0]) {
                first[0] = false;
                return new RemoteApiException(409, RemoteCodes.CONFLICT, "clone");
            }
            return RemoteTestSupport.heartbeatData(0, 5_000);
        }, RemoteJson::object);

        String oldId = h.credentials.instanceId().orElseThrow();
        h.client.heartbeatOnce();
        String newId = h.credentials.instanceId().orElseThrow();

        assertNotEquals(oldId, newId);
        assertFalse(h.client.state().isHalted());
        assertTrue(h.logger.warnings.stream().anyMatch(w -> w.contains("rotated instance id")));
        assertEquals(newId, h.store.row.instanceId());

        h.client.state().forceDue();
        h.client.heartbeatOnce();
        RemoteDto.HeartbeatReq retry = (RemoteDto.HeartbeatReq) h.transport.bodies.get(1);
        assertEquals(newId, retry.instanceId());
        assertEquals("CONNECTED", h.credentials.status());
    }

    @Test
    void threeConsecutive409sHaltWithoutFurtherRotation() throws Exception {
        Harness h = harness(Map.of(),
                path -> new RemoteApiException(409, RemoteCodes.CONFLICT, "clone"), RemoteJson::object);

        h.client.heartbeatOnce(); // rotates once
        String stableId = h.credentials.instanceId().orElseThrow();
        h.client.state().forceDue();
        h.client.heartbeatOnce(); // rotates twice
        String afterTwo = h.credentials.instanceId().orElseThrow();
        h.client.state().forceDue();
        h.client.heartbeatOnce(); // third conflict: halt, keep the id

        assertEquals(afterTwo, h.credentials.instanceId().orElseThrow());
        assertNotEquals(stableId, afterTwo);
        assertTrue(h.client.state().isHalted());
        assertTrue(h.client.statusInfo().haltReason().contains("conflicts"));

        int calls = h.transport.paths.size();
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(calls, h.transport.paths.size(), "a halted client must stop all outbound calls");
    }

    @Test
    void forbiddenKeyStopsOutboundTrafficWithoutClearingTheKey() throws Exception {
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(403, RemoteCodes.FORBIDDEN, "missing scope"), RemoteJson::object);
        String instanceId = h.credentials.instanceId().orElseThrow();

        h.client.heartbeatOnce();

        assertTrue(h.client.state().isHalted());
        assertTrue(h.credentials.hasKey());
        assertEquals(instanceId, h.credentials.instanceId().orElseThrow());
        int calls = h.transport.paths.size();
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        h.client.reportStatusOnce();
        assertEquals(calls, h.transport.paths.size());
        assertFalse(h.client.statusInfo().connected());
    }

    @Test
    void unauthorizedKeyIsMarkedRevokedWithoutClearingTheCredential() throws Exception {
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(401, RemoteCodes.UNAUTHORIZED, "bad key"), RemoteJson::object);
        String instanceId = h.credentials.instanceId().orElseThrow();

        h.client.heartbeatOnce();

        assertEquals("REVOKED", h.credentials.status());
        assertTrue(h.client.state().isHalted());
        assertTrue(h.credentials.hasKey());
        assertEquals(instanceId, h.credentials.instanceId().orElseThrow());
        int calls = h.transport.paths.size();
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(calls, h.transport.paths.size());
    }

    @Test
    void viewersFromHeartbeatGateStatusReporting() throws Exception {
        int[] viewers = {0};
        Harness h = harness(Map.of(), path ->
                path.equals("/heartbeat") ? RemoteTestSupport.heartbeatData(viewers[0], 1_000) : RemoteJson.object(),
                RemoteJson::object);

        h.client.heartbeatOnce();
        h.client.reportStatusOnce();
        assertEquals(List.of("/heartbeat"), h.transport.paths);
        assertEquals(0, h.client.state().viewers());

        viewers[0] = 3;
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        h.client.reportStatusOnce();
        assertEquals(List.of("/heartbeat", "/heartbeat", "/status"), h.transport.paths);
        assertEquals(3, h.client.state().viewers());
        assertEquals(1_000, h.client.state().reportIntervalMs());
    }

    @Test
    void oversizedStatusPayloadIsShrunkBeforeSending() throws Exception {
        JsonObject large = RemoteJson.object();
        large.addProperty("huge", "x".repeat(2_048));
        large.addProperty("onlinePlayers", 7);
        Harness h = harness(Map.of(), 64,
                path -> RemoteTestSupport.heartbeatData(1, 1_000), () -> large);

        h.client.state().forceDue();
        h.client.heartbeatOnce(); // N must report a viewer before status is allowed
        h.client.reportStatusOnce();

        RemoteDto.StatusReq sent = (RemoteDto.StatusReq) h.transport.bodies.get(1);
        assertTrue(RemoteJson.write(sent.data()).getBytes(StandardCharsets.UTF_8).length <= 64);
        assertEquals(7, RemoteJson.number(sent.data(), "onlinePlayers", -1));
        assertFalse(sent.data().has("huge"));
    }

    @Test
    void fitKeepsTheHighestValueScalarFieldsWithinTheLimit() {
        JsonObject source = RemoteJson.object();
        source.addProperty("onlinePlayers", 12);
        source.addProperty("servers", 3);
        source.addProperty("note", "y".repeat(100));

        JsonObject fitted = RemoteClient.fit(source, 60);

        assertEquals(12, RemoteJson.number(fitted, "onlinePlayers", -1));
        assertEquals(3, RemoteJson.number(fitted, "servers", -1));
        assertFalse(fitted.has("note"));
        assertTrue(RemoteJson.write(fitted).getBytes(StandardCharsets.UTF_8).length <= 60);
    }

    @Test
    void fitPreservesMetadataAndAuditWhenTheyFitAndDropsThemWhenTight() {
        JsonObject source = RemoteJson.object();
        source.addProperty("onlinePlayers", 12);
        source.addProperty("servers", 3);
        source.addProperty("declaredServers", 4);
        source.addProperty("protocolVersion", 1);
        source.addProperty("pluginVersion", "2.1.1");
        source.add("capabilities", new com.google.gson.JsonArray());
        JsonObject last = RemoteJson.object();
        last.addProperty("id", "cmd-1");
        last.addProperty("method", "status");
        last.addProperty("result", "OK");
        source.add("lastCommandResult", last);
        source.addProperty("huge", "x".repeat(2_000));

        JsonObject roomy = RemoteClient.fit(source, 500);
        assertEquals(4, roomy.get("declaredServers").getAsInt());
        assertEquals(1, roomy.get("protocolVersion").getAsInt());
        assertTrue(roomy.has("capabilities"));
        assertEquals("cmd-1", roomy.getAsJsonObject("lastCommandResult").get("id").getAsString());
        assertFalse(roomy.has("huge"));
        assertTrue(RemoteJson.write(roomy).getBytes(StandardCharsets.UTF_8).length <= 500);

        JsonObject tight = RemoteClient.fit(source, 60);
        assertEquals(12, RemoteJson.number(tight, "onlinePlayers", -1));
        assertFalse(tight.has("capabilities"));
        assertTrue(RemoteJson.write(tight).getBytes(StandardCharsets.UTF_8).length <= 60);
    }

    @Test
    void completedCommandIsRecordedInTheStatusAuditLog() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store);
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase auditDb =
                RemoteTestSupport.auditDatabase();
        try {
            RemoteAuditLog audit = new RemoteAuditLog(auditDb);
            audit.init();
            RemoteClient client = RemoteTestSupport.client(credentials,
                    new RemoteTestSupport.FakeTransport(), new RemoteTestSupport.FakeOutbox(),
                    new RpcRegistry((method, params) -> RemoteJson.object()),
                    new RemoteTestSupport.FakeLogger(), RemoteJson::object, -1, audit);
            client.forceRunning(true);

            client.handleCommand(new RemoteDto.CommandFrame(1L, "cmd-9", "status", RemoteJson.object(), 1L));

            RemoteAuditLog.Entry entry = audit.last().orElseThrow();
            assertEquals("cmd-9", entry.commandId());
            assertEquals("status", entry.method());
            assertEquals("OK", entry.result());
        } finally {
            auditDb.close();
        }
    }

    @Test
    void commandResultIsPersistedBeforeUploadAndReplayIsIgnored() throws Exception {
        Harness h = harness(Map.of(), path -> RemoteJson.object(), RemoteJson::object);
        h.transport.responder = path -> {
            assertEquals(1, h.outbox.count(), "the result must be in H2 before the POST is attempted");
            return RemoteJson.object();
        };

        RemoteDto.CommandFrame frame =
                new RemoteDto.CommandFrame(1L, "cmd-1", "status", RemoteJson.object(), 10L);
        h.client.handleCommand(frame);

        assertEquals(List.of("/commands/cmd-1/result"), h.transport.paths);
        assertEquals(0, h.outbox.count());
        RemoteDto.CommandResultReq result =
                (RemoteDto.CommandResultReq) h.transport.bodies.get(0);
        assertEquals("cmd-1", result.commandId());
        assertEquals("OK", result.result());

        h.client.handleCommand(frame); // replay after reconnect
        assertEquals(1, h.transport.paths.size());
    }

    @Test
    void failedResultUploadStaysInTheOutboxUntilAcknowledged() throws Exception {
        boolean[] fail = {true};
        Harness h = harness(Map.of(), path -> {
            if (path.startsWith("/commands/") && fail[0]) {
                return new IOException("connection reset");
            }
            return RemoteJson.object();
        }, RemoteJson::object);

        h.client.handleCommand(
                new RemoteDto.CommandFrame(1L, "cmd-2", "status", RemoteJson.object(), 10L));
        assertEquals(1, h.outbox.count());

        fail[0] = false;
        h.client.flushOutbox();
        assertEquals(0, h.outbox.count());
        assertEquals(2, h.transport.paths.size());
    }

    @Test
    void disabledRemoteLogsLocalizedInfoInsteadOfWarning() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials =
                RemoteTestSupport.credentials(store, Map.of("enable", false));
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = RemoteTestSupport.client(
                credentials, new RemoteTestSupport.FakeTransport(), new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()), logger, RemoteJson::object);

        client.start();

        assertTrue(logger.warnings.isEmpty(), "an opt-in feature must not warn when off");
        assertEquals(List.of("remote-disabled-info"), logger.infos);
        assertFalse(client.isRunning());
    }

    @Test
    void disabledReasonListsEveryBlockingCondition() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials =
                RemoteTestSupport.credentials(store, Map.of("enable", false, "endpoint", ""));
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = disabledClient(credentials, logger);

        client.start();

        assertEquals(
                List.of("remote-disabled-info (DISABLE/KEY_EMPTY/NO_ENDPOINT)"),
                logger.infos);
        assertFalse(client.isRunning());
    }

    @Test
    void blankEndpointAloneBlocksConnection() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials =
                RemoteTestSupport.credentials(store, Map.of("enable", true, "endpoint", ""));
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = disabledClient(credentials, logger);

        client.start();

        assertEquals(List.of("remote-disabled-info (NO_ENDPOINT)"), logger.infos);
        assertFalse(client.isRunning());
    }

    @Test
    void keyHintAppearsOnlyWhenEnabledAndKeyMissing() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials =
                RemoteTestSupport.credentials(store, Map.of("enable", true));
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();

        disabledClient(credentials, logger).start();

        assertEquals(2, logger.infos.size());
        assertEquals("remote-disabled-info (KEY_EMPTY)", logger.infos.get(0));
        assertTrue(logger.infos.get(1).startsWith("remote-key-hint"));
    }

    @Test
    void versionFieldsAreClampedToServerLimit() throws Exception {
        assertEquals("unknown", RemoteClient.clampVersion(null));
        assertEquals("unknown", RemoteClient.clampVersion("   "));
        assertEquals("2.1.0", RemoteClient.clampVersion("  2.1.0  "));
        String longVersion = "Velocity " + "Z".repeat(100);
        assertEquals(64, RemoteClient.clampVersion(longVersion).length());

        // The clamped value is what actually goes on the wire in the heartbeat payload.
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store);
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        RemoteTestSupport.FakeTransport transport = new RemoteTestSupport.FakeTransport();
        RemoteClient client = new RemoteClient(credentials, transport, new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()), new RemoteTestSupport.FakeLogger(),
                RemoteJson::object, "2.1.0", longVersion, template -> template.getKey(), -1,
                new RemoteTestSupport.DirectExecutor(), new RemoteTestSupport.DirectExecutor());
        client.forceRunning(true);
        client.state().forceDue();
        client.heartbeatOnce();

        assertEquals(1, transport.bodies.size());
        RemoteDto.HeartbeatReq sent = (RemoteDto.HeartbeatReq) transport.bodies.get(0);
        assertTrue(sent.proxyVersion().length() <= 64);
        assertTrue(sent.pluginVersion().length() <= 64);
    }

    @Test
    void debugLogsExposeHeartbeatStatusAndIncomingCommandDetails() throws Exception {
        Harness h = harness(Map.of(), path -> RemoteTestSupport.heartbeatData(4, 5_000), RemoteJson::object);

        h.client.heartbeatOnce();
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote heartbeat #")
                && s.contains(" sending:") && s.contains("instance=")), h.logger.debugs.toString());
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote heartbeat #")
                && s.contains(" ok:") && s.contains("viewers=4")), h.logger.debugs.toString());

        h.client.reportStatusOnce();
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote status #")
                && s.contains(" sending:") && s.contains("data=")), h.logger.debugs.toString());

        JsonObject params = RemoteJson.object();
        params.addProperty("message", "hello-debug");
        h.client.handleCommand(new RemoteDto.CommandFrame(7L, "cmd-dbg", "broadcast", params, 10L));

        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote command received")
                && s.contains("id=cmd-dbg") && s.contains("method=broadcast")
                && s.contains("hello-debug")), h.logger.debugs.toString());
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote command cmd-dbg finished")
                && s.contains("result=OK")), h.logger.debugs.toString());
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote result uploading")
                && s.contains("command=cmd-dbg")), h.logger.debugs.toString());
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote result acknowledged")
                && s.contains("command=cmd-dbg")), h.logger.debugs.toString());
    }

    @Test
    void disabledIntegrationStopsHeartbeatAndNotifiesOnce() throws Exception {
        // Literal mirrors InstanceCodes.DISABLED in the NitroWater server / BFF proxy.
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(503, "instance_integration_disabled",
                        "VeloChatX instance integration is disabled"), RemoteJson::object);

        h.client.heartbeatOnce();
        h.client.state().forceDue();
        h.client.heartbeatOnce();

        assertTrue(h.client.state().isHalted());
        assertEquals(List.of("remote-site-disabled"), h.logger.warnings);
        assertEquals(1, h.transport.paths.size(), "a halted client must stop all outbound calls");
        assertTrue(h.credentials.hasKey(), "the local credential must not be cleared");
        assertEquals("DISCONNECTED", h.credentials.status());
    }

    @Test
    void transientServerErrorWarnsOnceAndDoesNotRetryEveryTick() throws Exception {
        // Mirrors a BFF proxy 502: an error code the client does not know about.
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(502, "upstream_unavailable", "上游服务不可用，请稍后重试"),
                RemoteJson::object);

        h.client.heartbeatOnce();
        assertEquals(1, h.transport.paths.size());
        assertEquals(1, h.logger.warnings.size(), "the outage is reported once");
        assertTrue(h.logger.warnings.get(0).contains("Remote connection lost"));
        assertFalse(h.client.state().isHalted(), "a 5xx is transient, never a terminal halt");

        // Same loop tick again: the schedule must now be pushed out, not retried every 1s.
        h.client.heartbeatOnce();
        assertEquals(1, h.transport.paths.size());

        // After the next due time it retries, but stays quiet (debug only).
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(2, h.transport.paths.size());
        assertEquals(1, h.logger.warnings.size(), "later attempts must not spam warnings");
    }

    @Test
    void explicitConnectReArmsClientHaltedByDisabledIntegration() throws Exception {
        boolean[] first = {true};
        Harness h = harness(Map.of(), path -> {
            if (first[0]) {
                first[0] = false;
                return new RemoteApiException(503, "instance_integration_disabled", "disabled");
            }
            return RemoteTestSupport.heartbeatData(0, 5_000);
        }, RemoteJson::object);

        h.client.heartbeatOnce();
        assertTrue(h.client.state().isHalted());

        h.client.start(); // explicit /velochatx remote connect
        assertFalse(h.client.state().isHalted());

        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(2, h.transport.paths.size());
        assertEquals("CONNECTED", h.credentials.status());
    }

    private static RemoteClient disabledClient(RemoteCredentialService credentials,
                                               RemoteTestSupport.FakeLogger logger) {
        return new RemoteClient(
                credentials,
                new RemoteTestSupport.FakeTransport(),
                new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()),
                logger,
                RemoteJson::object,
                "2.1.0",
                "3.4.0",
                template -> template.getKey() + " (%s)",
                -1,
                new RemoteTestSupport.DirectExecutor(),
                new RemoteTestSupport.DirectExecutor());
    }

    private static Harness harness(Map<String, Object> config, Function<String, Object> responder,
                                   Supplier<JsonObject> statusSupplier) throws Exception {
        return harness(config, -1, responder, statusSupplier);
    }

    private static Harness harness(Map<String, Object> config, int payloadLimitOverride,
                                   Function<String, Object> responder,
                                   Supplier<JsonObject> statusSupplier) throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store, config);
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        RemoteTestSupport.FakeTransport transport = new RemoteTestSupport.FakeTransport();
        transport.responder = responder;
        RemoteTestSupport.FakeOutbox outbox = new RemoteTestSupport.FakeOutbox();
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RpcRegistry rpc = new RpcRegistry((method, params) -> {
            JsonObject data = RemoteJson.object();
            data.addProperty("method", method);
            return data;
        });
        RemoteClient client = RemoteTestSupport.client(credentials, transport, outbox, rpc, logger,
                statusSupplier, payloadLimitOverride);
        client.forceRunning(true);
        return new Harness(credentials, store, transport, outbox, logger, client);
    }

    private record Harness(RemoteCredentialService credentials, RemoteTestSupport.FakeStore store,
                           RemoteTestSupport.FakeTransport transport, RemoteTestSupport.FakeOutbox outbox,
                           RemoteTestSupport.FakeLogger logger, RemoteClient client) {
    }
}
