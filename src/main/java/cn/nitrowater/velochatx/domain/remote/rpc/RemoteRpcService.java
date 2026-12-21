package cn.nitrowater.velochatx.domain.remote.rpc;

import com.google.gson.JsonObject;

import java.util.function.Supplier;

/**
 * Application-facing contract for the remote RPC surface. Implementations handle the explicit
 * methods declared by {@link RemoteCapability}; {@link RpcRegistry} wraps them into wire outcomes.
 */
public interface RemoteRpcService extends RpcRegistry.Handler {

    /**
     * Shared by the periodic status report and the {@code status} RPC.
     */
    Supplier<JsonObject> statusSupplier();
}
