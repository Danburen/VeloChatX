package cn.nitrowater.velochatx.domain.remote.rpc.handler;

import cn.nitrowater.velochatx.domain.broadcast.AnnouncementRequest;
import cn.nitrowater.velochatx.domain.broadcast.AnnouncementResult;
import cn.nitrowater.velochatx.domain.broadcast.AnnouncementScope;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastService;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcHandler;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;

/**
 * Explicit {@code announce} RPC capability: validates structured params
 * {@code {message, scope, target}} and delivers through the shared announcement core.
 */
public final class RemoteAnnounceService implements RpcHandler {

    private final BroadcastService broadcastService;

    public RemoteAnnounceService(BroadcastService broadcastService) {
        this.broadcastService = broadcastService;
    }

    @Override
    public List<RemoteCapability> getSupportedCapabilities() {
        return List.of(RemoteCapability.ANNOUNCE);
    }

    @Override
    public JsonObject execute(RemoteCapability capability, JsonObject params) {
        if (capability != RemoteCapability.ANNOUNCE) {
            throw new IllegalArgumentException("Unsupported RPC capability: " + capability);
        }
        JsonElement rawMessage = params == null ? null : params.get("message");
        if (rawMessage == null || !rawMessage.isJsonPrimitive()
                || !rawMessage.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("message is required");
        }
        String message = rawMessage.getAsString();
        if (message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
        String scopeToken = optionalString(params, "scope", AnnouncementScope.ALL.token());
        AnnouncementScope scope = AnnouncementScope.fromToken(scopeToken)
                .orElseThrow(() -> new IllegalArgumentException("invalid scope: " + scopeToken));
        String target = optionalString(params, "target", null);
        if (target != null && target.isBlank()) {
            target = null;
        }
        if (scope != AnnouncementScope.ALL && target == null) {
            throw new IllegalArgumentException("target is required for scope " + scope.token());
        }
        AnnouncementResult result = broadcastService.announce(
                new AnnouncementRequest(message, scope, target));
        JsonObject data = RemoteJson.object();
        data.addProperty("sent", true);
        data.addProperty("scope", result.scope().token());
        data.addProperty("target", result.target() == null ? "" : result.target());
        data.addProperty("servers", result.serverCount());
        return data;
    }

    private static String optionalString(JsonObject params, String name, String fallback) {
        JsonElement raw = params == null ? null : params.get(name);
        if (raw == null || raw.isJsonNull()) {
            return fallback;
        }
        if (!raw.isJsonPrimitive() || !raw.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(name + " must be a string");
        }
        return raw.getAsString();
    }
}
