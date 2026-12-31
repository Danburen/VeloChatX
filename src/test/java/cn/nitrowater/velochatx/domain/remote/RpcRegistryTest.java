package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.waterapi.utils.JsonUtil;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcHandler;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcResult;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RpcRegistryTest {

    @Test
    void exposesExplicitStatusAndAnnounceCapabilities() {
        assertEquals(Set.of("status", "announce"), RemoteCapability.methods());
        assertEquals(RemoteCapability.STATUS, RemoteCapability.fromMethod("status").orElseThrow());
        assertEquals(RemoteCapability.ANNOUNCE, RemoteCapability.fromMethod("announce").orElseThrow());
        for (String method : List.of("execute", "onlinePlayers", "broadcast", "reload", "queryAuditLog")) {
            assertTrue(RemoteCapability.fromMethod(method).isEmpty(), method);
        }
        assertTrue(RemoteCapability.fromMethod(null).isEmpty());
    }

    @Test
    void unknownMethodsNeverReachTheHandler() {
        List<RemoteCapability> invoked = new ArrayList<>();
        RpcRegistry registry = new RpcRegistry(
                handler(List.of(RemoteCapability.STATUS, RemoteCapability.ANNOUNCE), (capability, params) -> {
                    invoked.add(capability);
                    return JsonUtil.object();
                }));

        for (String method : List.of("exec", "onlinePlayers", "broadcast", "reload")) {
            RpcResult outcome = registry.dispatch(method, JsonUtil.object());
            assertEquals("ERROR", outcome.status(), method);
            assertTrue(outcome.message().contains("unknown method"), method);
        }
        assertTrue(invoked.isEmpty());
        assertEquals("ERROR", registry.dispatch(null, null).status());
        assertTrue(invoked.isEmpty());
    }

    @Test
    void handlersAreRoutedByDeclaredCapabilityAndReceiveTheResolvedCapability() {
        List<RemoteCapability> invoked = new ArrayList<>();
        RpcRegistry registry = new RpcRegistry(
                handler(List.of(RemoteCapability.STATUS), (capability, params) -> {
                    invoked.add(capability);
                    JsonObject data = JsonUtil.object();
                    data.addProperty("onlinePlayers", 3);
                    return data;
                }),
                handler(List.of(RemoteCapability.ANNOUNCE), (capability, params) -> {
                    invoked.add(capability);
                    JsonObject data = JsonUtil.object();
                    data.addProperty("sent", true);
                    return data;
                }));

        RpcResult status = registry.dispatch("status", JsonUtil.object());
        RpcResult announce = registry.dispatch("announce", JsonUtil.object());

        assertEquals(List.of(RemoteCapability.STATUS, RemoteCapability.ANNOUNCE), invoked);
        assertEquals("OK", status.status());
        assertEquals(3, status.data().get("onlinePlayers").getAsInt());
        assertEquals("OK", announce.status());
        assertTrue(announce.data().get("sent").getAsBoolean());
    }

    @Test
    void oneHandlerCanDeclareMultipleCapabilities() {
        List<RemoteCapability> invoked = new ArrayList<>();
        RpcRegistry registry = new RpcRegistry(
                handler(List.of(RemoteCapability.STATUS, RemoteCapability.ANNOUNCE), (capability, params) -> {
                    invoked.add(capability);
                    return JsonUtil.object();
                }));

        assertEquals("OK", registry.dispatch("status", JsonUtil.object()).status());
        assertEquals("OK", registry.dispatch("announce", JsonUtil.object()).status());
        assertEquals(List.of(RemoteCapability.STATUS, RemoteCapability.ANNOUNCE), invoked);
    }

    @Test
    void capabilityWithoutRegisteredHandlerReturnsError() {
        RpcRegistry registry = new RpcRegistry(
                handler(List.of(RemoteCapability.STATUS), (capability, params) -> JsonUtil.object()));

        RpcResult outcome = registry.dispatch("announce", JsonUtil.object());

        assertEquals("ERROR", outcome.status());
        assertTrue(outcome.message().contains("no handler registered"));
    }

    @Test
    void registrationRejectsDuplicatesEmptyDeclarationsAndNullEntries() {
        RpcHandler announce = handler(List.of(RemoteCapability.ANNOUNCE),
                (capability, params) -> JsonUtil.object());

        assertThrows(IllegalArgumentException.class, () -> new RpcRegistry(announce, announce));
        assertThrows(IllegalArgumentException.class, () -> new RpcRegistry((RpcHandler) null));
        assertThrows(IllegalArgumentException.class, () -> new RpcRegistry(
                handler(List.of(), (capability, params) -> JsonUtil.object())));
        assertThrows(IllegalArgumentException.class, () -> new RpcRegistry(
                handler(null, (capability, params) -> JsonUtil.object())));
        assertThrows(IllegalArgumentException.class, () -> new RpcRegistry(
                handler(java.util.Arrays.asList(RemoteCapability.STATUS, null),
                        (capability, params) -> JsonUtil.object())));
    }

    @Test
    void handlerFailureIsReportedAsErrorWithBoundedMessage() {
        RpcRegistry registry = new RpcRegistry(
                handler(List.of(RemoteCapability.STATUS), (capability, params) -> {
                    throw new IllegalStateException("x".repeat(900));
                }));

        RpcResult outcome = registry.dispatch("status", null);

        assertEquals("ERROR", outcome.status());
        assertEquals(512, outcome.message().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }

    @Test
    void outcomeResultsAreLimitedToOkErrorTimeoutAndBounded() {
        JsonObject data = JsonUtil.object();
        data.addProperty("sent", true);
        assertEquals("OK", RpcResult.ok(data).status());
        assertEquals(data, RpcResult.ok(data).data());
        assertEquals("TIMEOUT", RpcResult.timeout().status());
        assertEquals("execution failed", RpcResult.error(null).message());
        assertEquals(512, RpcResult.error("x".repeat(900)).message()
                .getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }

    private static RpcHandler handler(List<RemoteCapability> capabilities, TestAction action) {
        return new RpcHandler() {
            @Override
            public List<RemoteCapability> getSupportedCapabilities() {
                return capabilities;
            }

            @Override
            public JsonObject execute(RemoteCapability capability, JsonObject params) throws Exception {
                return action.execute(capability, params);
            }
        };
    }

    @FunctionalInterface
    private interface TestAction {
        JsonObject execute(RemoteCapability capability, JsonObject params) throws Exception;
    }
}
