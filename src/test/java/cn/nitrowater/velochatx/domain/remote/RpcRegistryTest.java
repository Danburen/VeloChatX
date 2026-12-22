package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcOutcome;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;

class RpcRegistryTest {

    @Test
    void exposesOnlyStatusUntilMoreCapabilitiesAreAdded() {
        assertEquals(Set.of("status"), RemoteCapability.methods());
        assertEquals(RemoteCapability.STATUS, RemoteCapability.fromMethod("status").orElseThrow());
        for (String method : List.of("execute", "onlinePlayers", "broadcast", "reload", "queryAuditLog")) {
            assertTrue(RemoteCapability.fromMethod(method).isEmpty(), method);
        }
        assertTrue(RemoteCapability.fromMethod(null).isEmpty());
    }

    @Test
    void unknownMethodsNeverReachTheHandler() {
        List<String> invoked = new ArrayList<>();
        RpcRegistry registry = new RpcRegistry((method, params) -> {
            invoked.add(method);
            return RemoteJson.object();
        });

        for (String method : List.of("exec", "onlinePlayers", "broadcast", "reload")) {
            RpcOutcome outcome = registry.dispatch(method, RemoteJson.object());
            assertEquals("ERROR", outcome.result(), method);
            assertTrue(outcome.error().contains("unknown method"), method);
        }
        assertTrue(invoked.isEmpty());
        assertEquals("ERROR", registry.dispatch(null, null).result());
        assertTrue(invoked.isEmpty());
    }

    @Test
    void statusReachesTheHandlerAndSuccessfulDataIsReturned() {
        List<String> invoked = new ArrayList<>();
        RpcRegistry registry = new RpcRegistry((method, params) -> {
            invoked.add(method);
            JsonObject data = RemoteJson.object();
            data.addProperty("onlinePlayers", 3);
            return data;
        });

        RpcOutcome outcome = registry.dispatch("status", RemoteJson.object());

        assertEquals(List.of("status"), invoked);
        assertEquals("OK", outcome.result());
        assertEquals(3, outcome.data().get("onlinePlayers").getAsInt());
    }

    @Test
    void handlerFailureIsReportedAsErrorWithBoundedMessage() {
        RpcRegistry registry = new RpcRegistry((method, params) -> {
            throw new IllegalStateException("x".repeat(900));
        });

        RpcOutcome outcome = registry.dispatch("status", null);

        assertEquals("ERROR", outcome.result());
        assertEquals(512, outcome.error().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }

    @Test
    void outcomeResultsAreLimitedToOkErrorTimeoutAndBounded() {
        JsonObject data = RemoteJson.object();
        data.addProperty("sent", true);
        assertEquals("OK", RpcOutcome.ok(data).result());
        assertEquals(data, RpcOutcome.ok(data).data());
        assertEquals("TIMEOUT", RpcOutcome.timeout().result());
        assertEquals("execution failed", RpcOutcome.error(null).error());
        assertEquals(512, RpcOutcome.error("x".repeat(900)).error()
                .getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }
}
