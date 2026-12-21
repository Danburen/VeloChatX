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
    void supportsExactlyTheFiveExplicitMethods() {
        assertEquals(Set.of("status", "onlinePlayers", "queryAuditLog", "broadcast", "reload"),
                RemoteCapability.methods());
        for (String method : RemoteCapability.methods()) {
            assertTrue(RemoteCapability.fromMethod(method).isPresent());
        }
        assertTrue(RemoteCapability.fromMethod("execute").isEmpty());
    }

    @Test
    void unknownMethodsNeverReachTheHandler() {
        List<String> invoked = new ArrayList<>();
        RpcRegistry registry = new RpcRegistry((method, params) -> {
            invoked.add(method);
            return RemoteJson.object();
        });

        RpcOutcome outcome = registry.dispatch("exec", RemoteJson.object());

        assertEquals("ERROR", outcome.result());
        assertTrue(outcome.error().contains("unknown method"));
        assertTrue(invoked.isEmpty());
        assertEquals("ERROR", registry.dispatch(null, null).result());
        assertTrue(invoked.isEmpty());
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
    void outcomeResultsAreLimitedToOkErrorTimeout() {
        JsonObject data = RemoteJson.object();
        data.addProperty("sent", true);
        assertEquals("OK", RpcOutcome.ok(data).result());
        assertEquals(data, RpcOutcome.ok(data).data());
        assertEquals("TIMEOUT", RpcOutcome.timeout().result());
        assertEquals("execution failed", RpcOutcome.error(null).error());
    }
}
