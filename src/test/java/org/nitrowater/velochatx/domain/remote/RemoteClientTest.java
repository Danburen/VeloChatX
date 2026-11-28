package org.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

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
        Harness h = harness(Map.of("remote.payload-limit", 64),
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

    private static Harness harness(Map<String, Object> config, Function<String, Object> responder,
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
        RemoteClient client = RemoteTestSupport.client(credentials, transport, outbox, rpc, logger, statusSupplier);
        client.forceRunning(true);
        return new Harness(credentials, store, transport, outbox, logger, client);
    }

    private record Harness(RemoteCredentialService credentials, RemoteTestSupport.FakeStore store,
                           RemoteTestSupport.FakeTransport transport, RemoteTestSupport.FakeOutbox outbox,
                           RemoteTestSupport.FakeLogger logger, RemoteClient client) {
    }
}
