package cn.nitrowater.velochatx.domain.remote.rpc;

import cn.nitrowater.velochatx.domain.remote.RemoteClient;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import com.google.gson.JsonObject;

import java.util.function.IntSupplier;

/**
 * Minimal read-only status snapshot for the NitroWater instance card: online player count and
 * version fields. The instance identity, display name and start time already travel in the
 * heartbeat; everything else the old monitor exposed is intentionally gone.
 */
public final class RemoteStatusService implements RpcRegistry.Handler {

    private final IntSupplier onlinePlayerCount;
    private final String pluginVersion;
    private final String proxyVersion;

    public RemoteStatusService(IntSupplier onlinePlayerCount, String pluginVersion, String proxyVersion) {
        this.onlinePlayerCount = onlinePlayerCount;
        this.pluginVersion = RemoteClient.clampVersion(pluginVersion);
        this.proxyVersion = RemoteClient.clampVersion(proxyVersion);
    }

    @Override
    public JsonObject execute(String method, JsonObject params) {
        if (!RemoteCapability.STATUS.method().equals(method)) {
            throw new IllegalArgumentException("Unsupported RPC method: " + method);
        }
        JsonObject data = RemoteJson.object();
        data.addProperty("state", "RUNNING");
        data.addProperty("onlinePlayers", Math.max(0, onlinePlayerCount.getAsInt()));
        data.addProperty("pluginVersion", pluginVersion);
        data.addProperty("proxyVersion", proxyVersion);
        return data;
    }
}
