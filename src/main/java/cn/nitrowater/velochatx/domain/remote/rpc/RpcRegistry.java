package cn.nitrowater.velochatx.domain.remote.rpc;

import com.google.gson.JsonObject;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;

/**
 * Explicit RPC dispatcher. Supported methods come from {@link RemoteCapability}; there is
 * deliberately no generic command endpoint and no reflection-based method resolution, so an
 * unknown {@code method} is answered with {@code ERROR} and never executed.
 */
public final class RpcRegistry {

    @FunctionalInterface
    public interface Handler {
        JsonObject execute(String method, JsonObject params) throws Exception;
    }

    private final Handler handler;

    public RpcRegistry(Handler handler) {
        this.handler = handler;
    }

    public RpcOutcome dispatch(String method, JsonObject params) {
        if (RemoteCapability.fromMethod(method).isEmpty()) {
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
