package cn.nitrowater.velochatx.domain.remote.rpc.handler;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDefaults;
import cn.nitrowater.waterapi.utils.JsonUtil;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcHandler;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.function.IntSupplier;

/**
 * Minimal read-only status snapshot for the NitroWater instance card: online player count and
 * version fields. The instance identity, display name and start time already travel in the
 * heartbeat; everything else the old monitor exposed is intentionally gone.
 */
public final class RemoteStatusService implements RpcHandler {

    private final IntSupplier onlinePlayerCount;
    private final String pluginVersion;
    private final String proxyVersion;

    public RemoteStatusService(IntSupplier onlinePlayerCount, String pluginVersion, String proxyVersion) {
        this.onlinePlayerCount = onlinePlayerCount;
        this.pluginVersion = RemoteDefaults.clampVersion(pluginVersion);
        this.proxyVersion = RemoteDefaults.clampVersion(proxyVersion);
    }

    @Override
    public List<RemoteCapability> getSupportedCapabilities() {
        return List.of(RemoteCapability.STATUS);
    }

    @Override
    public JsonObject execute(RemoteCapability capability, JsonObject params) {
        if (capability != RemoteCapability.STATUS) {
            throw new IllegalArgumentException("Unsupported RPC capability: " + capability);
        }
        JsonObject data = JsonUtil.object();
        data.addProperty("state", "RUNNING");
        data.addProperty("onlinePlayers", Math.max(0, onlinePlayerCount.getAsInt()));
        data.addProperty("pluginVersion", pluginVersion);
        data.addProperty("proxyVersion", proxyVersion);
        return data;
    }
}
