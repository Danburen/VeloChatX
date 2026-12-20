package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import cn.nitrowater.velochatx.domain.shared.DiagnosticsService;
import cn.nitrowater.velochatx.domain.shared.StatusSnapshot;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Implementations of the four whitelisted RPC methods. Velocity API mutations are marshalled
 * onto the proxy's main thread through {@link SchedulerService}; callers wait at most 10s.
 */
public final class RemoteRpcActions implements RpcRegistry.Handler {

    private final DiagnosticsService diagnostics;
    private final WProxyServer proxy;
    private final PlayerActionService actions;
    private final SchedulerService scheduler;
    private final Runnable reloadAction;

    public RemoteRpcActions(DiagnosticsService diagnostics, WProxyServer proxy,
                            PlayerActionService actions, SchedulerService scheduler,
                            Runnable reloadAction) {
        this.diagnostics = diagnostics;
        this.proxy = proxy;
        this.actions = actions;
        this.scheduler = scheduler;
        this.reloadAction = reloadAction;
    }

    /** Shared by the periodic status report and the {@code status} RPC. */
    public Supplier<JsonObject> statusSupplier() {
        return this::statusSummary;
    }

    private JsonObject statusSummary() {
        StatusSnapshot snapshot = diagnostics.snapshot();
        JsonObject data = RemoteJson.object();
        data.addProperty("onlinePlayers", proxy.getAllOnlinePlayers().size());
        data.addProperty("servers", snapshot.getServerOnline());
        data.addProperty("declaredServers", snapshot.getServerBound());
        data.addProperty("channels", snapshot.getChannelCount());
        data.addProperty("broadcasts", snapshot.getBroadcastMessageTotal());
        return data;
    }

    @Override
    public JsonObject execute(String method, JsonObject params) throws Exception {
        return switch (method) {
            case "status" -> onMain(() -> {
                JsonObject data = statusSummary();
                data.addProperty("state", "RUNNING");
                return data;
            });
            case "onlinePlayers" -> onMain(() -> {
                JsonObject data = RemoteJson.object();
                data.addProperty("count", proxy.getAllOnlinePlayers().size());
                data.addProperty("names", proxy.getAllOnlinePlayers().stream()
                        .map(player -> player.getLoginName())
                        .limit(40)
                        .toList().toString());
                return data;
            });
            case "broadcast" -> onMain(() -> {
                String message = RemoteJson.string(params, "message", "");
                if (message.isBlank()) {
                    throw new IllegalArgumentException("broadcast requires a non-empty message");
                }
                actions.broadcastToAll(message);
                JsonObject data = RemoteJson.object();
                data.addProperty("sent", true);
                return data;
            });
            case "reload" -> onMain(() -> {
                reloadAction.run();
                JsonObject data = RemoteJson.object();
                data.addProperty("reloaded", true);
                return data;
            });
            default -> throw new IllegalArgumentException("Unsupported RPC method: " + method);
        };
    }

    private <T> T onMain(Supplier<T> work) throws Exception {
        CompletableFuture<T> future = new CompletableFuture<>();
        scheduler.schedule(() -> {
            try {
                future.complete(work.get());
            } catch (Throwable e) {
                future.completeExceptionally(e);
            }
        }, 0L, TimeUnit.MILLISECONDS);
        return future.get(RemoteDefaults.RPC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }
}
