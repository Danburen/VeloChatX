package org.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;

import java.util.Set;

/**
 * Explicit RPC whitelist. There is deliberately no reflection-based method resolution: an
 * unknown {@code method} is answered with {@code ERROR} and never executed.
 */
public final class RpcRegistry {

    public static final Set<String> ALLOWED = Set.of("status", "onlinePlayers", "broadcast", "reload");

    @FunctionalInterface
    public interface Handler {
        JsonObject execute(String method, JsonObject params) throws Exception;
    }

    private final Handler handler;

    public RpcRegistry(Handler handler) {
        this.handler = handler;
    }

    public RpcOutcome dispatch(String method, JsonObject params) {
        if (method == null || !ALLOWED.contains(method)) {
            return RpcOutcome.error("unknown method: " + (method == null ? "<null>" : method));
        }
        try {
            return RpcOutcome.ok(handler.execute(method, params == null ? RemoteJson.object() : params));
        } catch (Exception e) {
            String message = e.getMessage();
            return RpcOutcome.error(message == null || message.isBlank()
                    ? e.getClass().getSimpleName() : message);
        }
    }
}
