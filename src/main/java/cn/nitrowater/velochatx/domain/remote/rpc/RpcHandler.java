package cn.nitrowater.velochatx.domain.remote.rpc;

import com.google.gson.JsonObject;

import java.util.List;

/**
 * One explicit remote RPC handler.
 * <p>
 * A handler declares the {@link RemoteCapability} values it serves; {@link RpcRegistry}
 * rejects duplicate registrations and routes only declared capabilities, so a handler can
 * never be reached through an unlisted method. There is deliberately no per-method interface
 * or generic command endpoint.
 * </p>
 */
public interface RpcHandler {

    /**
     * Capabilities served by this handler.
     *
     * @return non-empty list of supported capabilities
     */
    List<RemoteCapability> getSupportedCapabilities();

    /**
     * Execute one capability declared by {@link #getSupportedCapabilities()}.
     *
     * @param capability the capability resolved by {@link RpcRegistry}
     * @param params request parameters, never {@code null}
     * @return response data
     * @throws Exception when the request is invalid or execution fails
     */
    JsonObject execute(RemoteCapability capability, JsonObject params) throws Exception;
}
