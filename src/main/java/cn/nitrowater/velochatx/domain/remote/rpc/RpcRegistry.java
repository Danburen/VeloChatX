package cn.nitrowater.velochatx.domain.remote.rpc;

import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import com.google.gson.JsonObject;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Explicit RPC dispatcher. Supported methods come from {@link RemoteCapability}; each
 * {@link RpcHandler} declares the capabilities it serves. There is deliberately no generic
 * command endpoint and no reflection-based method resolution, so an unknown {@code method}
 * is answered with {@code ERROR} and never executed.
 */
public final class RpcRegistry {

    private final Map<RemoteCapability, RpcHandler> handlers;

    public RpcRegistry(RpcHandler... handlers) {
        EnumMap<RemoteCapability, RpcHandler> registered = new EnumMap<>(RemoteCapability.class);
        if (handlers != null) {
            for (RpcHandler handler : handlers) {
                register(registered, handler);
            }
        }
        this.handlers = Map.copyOf(registered);
    }

    private static void register(EnumMap<RemoteCapability, RpcHandler> registered, RpcHandler handler) {
        if (handler == null) {
            throw new IllegalArgumentException("handler is required");
        }
        List<RemoteCapability> supported = handler.getSupportedCapabilities();
        if (supported == null || supported.isEmpty()) {
            throw new IllegalArgumentException("handler must declare at least one capability");
        }
        for (RemoteCapability capability : supported) {
            if (capability == null) {
                throw new IllegalArgumentException("capability must not be null");
            }
            if (registered.putIfAbsent(capability, handler) != null) {
                throw new IllegalArgumentException("duplicate handler for capability: " + capability.method());
            }
        }
    }

    public RpcResult dispatch(String method, JsonObject params) {
        Optional<RemoteCapability> resolved = RemoteCapability.fromMethod(method);
        if (resolved.isEmpty()) {
            return RpcResult.error("unknown method: " + (method == null ? "<null>" : method));
        }
        RemoteCapability capability = resolved.get();
        RpcHandler handler = handlers.get(capability);
        if (handler == null) {
            return RpcResult.error("no handler registered for method: " + capability.method());
        }
        try {
            return RpcResult.ok(handler.execute(capability, params == null ? RemoteJson.object() : params));
        } catch (Exception e) {
            String message = e.getMessage();
            return RpcResult.error(message == null || message.isBlank()
                    ? e.getClass().getSimpleName() : message);
        }
    }
}
