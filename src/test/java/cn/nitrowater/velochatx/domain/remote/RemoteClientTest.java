package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteConnectionStatus;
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
        });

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
        assertEquals(RemoteConnectionStatus.CONNECTED, h.credentials.status());
    }

    @Test
    void threeConsecutive409sHaltWithoutFurtherRotation() throws Exception {
        Harness h = harness(Map.of(),
                path -> new RemoteApiException(409, RemoteCodes.CONFLICT, "clone"));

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
    void sseConflictRetriesSameIdBeforeRotatingAndRegistersTheNewIdImmediately() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteTestSupport.FakeTransport transport = new RemoteTestSupport.FakeTransport();
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store, Map.of());
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        String original = credentials.instanceId().orElseThrow();
        RemoteClient client = RemoteTestSupport.client(credentials, transport,
                new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()), logger);
        client.forceRunning(true);

        for (int i = 0; i < 6; i++) {
            client.handleError(new RemoteApiException(409, RemoteCodes.CONFLICT, "stale stream"), true);
            assertEquals(original, credentials.instanceId().orElseThrow(),
                    "a restart / close lag must not immediately rotate the UUID");
        }

        client.handleError(new RemoteApiException(409, RemoteCodes.CONFLICT, "real clone"), true);

        String rotated = credentials.instanceId().orElseThrow();
        assertNotEquals(original, rotated);
        assertEquals(List.of("/heartbeat"), transport.paths,
                "the rotated UUID must be registered before the next SSE open");
        assertEquals(RemoteTestSupport.KEY_ONE, credentials.apiKey());
        assertTrue(logger.warnings.stream().anyMatch(w -> w.contains("rotated instance id")));
    }

    @Test
    void sseNotFoundRequestsAnImmediateHeartbeat() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store, Map.of());
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        RemoteClient client = RemoteTestSupport.client(credentials,
                new RemoteTestSupport.FakeTransport(), new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()),
                new RemoteTestSupport.FakeLogger());
        client.forceRunning(true);
        long now = System.currentTimeMillis();
        client.state().heartbeatSent(now, 30_000L);
        assertFalse(client.state().heartbeatDue(now + 1_000L));

        client.handleError(new RemoteApiException(404, RemoteCodes.NOT_FOUND, "Instance not found"), true);

        assertTrue(client.state().heartbeatDue(now + 1_000L),
                "an SSE not_found must schedule a heartbeat immediately");
    }

    @Test
    void heartbeatNotFoundDoesNotRetryEveryTick() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store, Map.of());
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        RemoteClient client = RemoteTestSupport.client(credentials,
                new RemoteTestSupport.FakeTransport(), new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()),
                new RemoteTestSupport.FakeLogger());
        client.forceRunning(true);
        long now = System.currentTimeMillis();
        client.state().heartbeatSent(now, 30_000L);

        client.handleError(new RemoteApiException(404, RemoteCodes.NOT_FOUND, "wrong path"), false);

        assertFalse(client.state().heartbeatDue(now + 1_000L));
    }

    @Test
    void forbiddenKeyStopsOutboundTrafficWithoutClearingTheKey() throws Exception {
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(403, RemoteCodes.FORBIDDEN, "missing scope"));
        String instanceId = h.credentials.instanceId().orElseThrow();

        h.client.heartbeatOnce();

        assertTrue(h.client.state().isHalted());
        assertTrue(h.credentials.hasKey());
        assertEquals(instanceId, h.credentials.instanceId().orElseThrow());
        int calls = h.transport.paths.size();
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(calls, h.transport.paths.size());
        assertFalse(h.client.statusInfo().connected());
    }

    @Test
    void unauthorizedKeyIsMarkedRevokedWithoutClearingTheCredential() throws Exception {
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(401, RemoteCodes.UNAUTHORIZED, "bad key"));
        String instanceId = h.credentials.instanceId().orElseThrow();

        h.client.heartbeatOnce();

        assertEquals(RemoteConnectionStatus.REVOKED, h.credentials.status());
        assertTrue(h.client.state().isHalted());
        assertTrue(h.credentials.hasKey());
        assertEquals(instanceId, h.credentials.instanceId().orElseThrow());
        int calls = h.transport.paths.size();
        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(calls, h.transport.paths.size());
    }

    @Test
    void commandResultIsPersistedBeforeUploadAndReplayIsIgnored() throws Exception {
        Harness h = harness(Map.of(), path -> RemoteJson.object());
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
        });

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
                RemoteTestSupport.credentials(store, Map.of("remote.enable", false));
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = RemoteTestSupport.client(
                credentials, new RemoteTestSupport.FakeTransport(), new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()), logger);

        client.start();

        assertTrue(logger.warnings.isEmpty(), "an opt-in feature must not warn when off");
        assertEquals(List.of("remote-disabled-info"), logger.infos);
        assertFalse(client.isRunning());
    }

    @Test
    void disabledReasonListsEveryBlockingCondition() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials =
                RemoteTestSupport.credentials(store, Map.of("remote.enable", false, "remote.endpoint", ""));
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = disabledClient(credentials, logger);

        client.start();

        assertEquals(
                List.of("remote-disabled-info (DISABLE/KEY_EMPTY)"),
                logger.infos);
        assertFalse(client.isRunning());
    }

    @Test
    void keyHintAppearsOnlyWhenEnabledAndKeyMissing() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials =
                RemoteTestSupport.credentials(store, Map.of("remote.enable", true));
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
                "2.1.0", longVersion, template -> template.getKey(),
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
    void debugLogsExposeHeartbeatAndIncomingCommandDetails() throws Exception {
        Harness h = harness(Map.of(), path -> RemoteTestSupport.heartbeatData(4, 5_000));

        h.client.heartbeatOnce();
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote heartbeat #")
                && s.contains(" sending:") && s.contains("instance=")), h.logger.debugs.toString());
        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote heartbeat #")
                && s.contains(" ok:") && s.contains("displayName=instance-test")), h.logger.debugs.toString());

        h.client.handleCommand(new RemoteDto.CommandFrame(7L, "cmd-dbg", "status", RemoteJson.object(), 10L));

        assertTrue(h.logger.debugs.stream().anyMatch(s -> s.contains("Remote command received")
                && s.contains("id=cmd-dbg") && s.contains("method=status")), h.logger.debugs.toString());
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
                        "VeloChatX instance integration is disabled"));

        h.client.heartbeatOnce();
        h.client.state().forceDue();
        h.client.heartbeatOnce();

        assertTrue(h.client.state().isHalted());
        assertEquals(List.of("remote-site-disabled"), h.logger.warnings);
        assertEquals(1, h.transport.paths.size(), "a halted client must stop all outbound calls");
        assertTrue(h.credentials.hasKey(), "the local credential must not be cleared");
        assertEquals(RemoteConnectionStatus.DISCONNECTED, h.credentials.status());
    }

    @Test
    void transientServerErrorWarnsOnceAndDoesNotRetryEveryTick() throws Exception {
        // Mirrors a BFF proxy 502: an error code the client does not know about.
        Harness h = harness(Map.of(), path ->
                new RemoteApiException(502, "upstream_unavailable", "上游服务不可用，请稍后重试"));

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
        });

        h.client.heartbeatOnce();
        assertTrue(h.client.state().isHalted());

        h.client.start(); // explicit /velochatx remote connect
        assertFalse(h.client.state().isHalted());

        h.client.state().forceDue();
        h.client.heartbeatOnce();
        assertEquals(2, h.transport.paths.size());
        assertEquals(RemoteConnectionStatus.CONNECTED, h.credentials.status());
    }

    private static RemoteClient disabledClient(RemoteCredentialService credentials,
                                               RemoteTestSupport.FakeLogger logger) {
        return new RemoteClient(
                credentials,
                new RemoteTestSupport.FakeTransport(),
                new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()),
                logger,
                "2.1.0",
                "3.4.0",
                template -> template.getKey() + " (%s)",
                new RemoteTestSupport.DirectExecutor(),
                new RemoteTestSupport.DirectExecutor());
    }

    private static Harness harness(Map<String, Object> config,
                                   Function<String, Object> responder) throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = RemoteTestSupport.credentials(store, config);
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        RemoteTestSupport.FakeTransport transport = new RemoteTestSupport.FakeTransport();
        transport.responder = responder;
        RemoteTestSupport.FakeOutbox outbox = new RemoteTestSupport.FakeOutbox();
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RpcRegistry rpc = new RpcRegistry((method, params) -> RemoteJson.object());
        RemoteClient client = RemoteTestSupport.client(credentials, transport, outbox, rpc, logger);
        client.forceRunning(true);
        return new Harness(credentials, store, transport, outbox, logger, client);
    }

    private record Harness(RemoteCredentialService credentials, RemoteTestSupport.FakeStore store,
                           RemoteTestSupport.FakeTransport transport, RemoteTestSupport.FakeOutbox outbox,
                           RemoteTestSupport.FakeLogger logger, RemoteClient client) {
    }
}
