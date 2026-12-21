package cn.nitrowater.velochatx.domain.remote.rpc;

import cn.nitrowater.velochatx.domain.remote.RemoteClient;
import cn.nitrowater.velochatx.domain.remote.RemoteDefaults;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import cn.nitrowater.velochatx.domain.remote.audit.RemoteAuditLog;
import cn.nitrowater.velochatx.domain.shared.BindingDiagnostics;
import cn.nitrowater.velochatx.domain.shared.StatusSnapshot;
import cn.nitrowater.velochatx.domain.shared.VeloChatXOperations;
import cn.nitrowater.waterapi.domain.infra.io.database.PageRequest;
import cn.nitrowater.waterapi.domain.infra.io.database.PageResult;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Implementations of the explicit RPC methods. Velocity API mutations are marshalled onto the
 * proxy's main thread through {@link SchedulerService}; callers wait at most 10s.
 * <p>
 * Methods are registered explicitly in an action map (no reflection or generic command entry).
 * There is no local permission tier: the owner-facing dashboard reads
 * {@code requiresConfirmation} from the status capability list and prompts before sending system
 * operations such as {@code reload}.
 * </p>
 */
public final class RemoteRpcServiceImpl implements RemoteRpcService {

    private final VeloChatXOperations operations;
    private final SchedulerService scheduler;
    private final String pluginVersion;
    private final RemoteAuditLog auditLog;
    private final Map<RemoteCapability, Action> actions;
    public RemoteRpcServiceImpl(VeloChatXOperations operations,
                                SchedulerService scheduler,
                                String pluginVersion,
                                RemoteAuditLog auditLog) {
        this.operations = operations;
        this.scheduler = scheduler;
        this.pluginVersion = RemoteClient.clampVersion(pluginVersion);
        this.auditLog = auditLog;

        EnumMap<RemoteCapability, Action> map = new EnumMap<>(RemoteCapability.class);
        map.put(RemoteCapability.STATUS, params -> onMain(() -> {
            JsonObject data = statusSummary();
            data.addProperty("state", "RUNNING");
            return data;
        }));
        map.put(RemoteCapability.ONLINE_PLAYERS, params -> onMain(() -> {
            List<String> names = operations.onlinePlayerNames(40);
            JsonObject data = RemoteJson.object();
            data.addProperty("count", operations.onlinePlayerCount());
            // Keep the historical string field while exposing a proper JSON array too.
            data.addProperty("names", names.toString());
            JsonArray playerNames = new JsonArray();
            names.forEach(playerNames::add);
            data.add("playerNames", playerNames);
            return data;
        }));
        map.put(RemoteCapability.QUERY_AUDIT_LOG, this::queryAuditLog);
        map.put(RemoteCapability.BROADCAST, params -> onMain(() -> {
            String message = RemoteJson.string(params, "message", "");
            operations.broadcastToAll(message);
            JsonObject data = RemoteJson.object();
            data.addProperty("sent", true);
            return data;
        }));
        map.put(RemoteCapability.RELOAD, params -> onMain(() -> {
            operations.reloadAll();
            JsonObject data = RemoteJson.object();
            data.addProperty("reloaded", true);
            return data;
        }));
        this.actions = Map.copyOf(map);
    }

    private static int clampPage(long value) {
        if (value < 1L) {
            return 1;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    private static int clampPageSize(long value) {
        if (value < 1L) {
            return RemoteDefaults.AUDIT_PAGE_SIZE_DEFAULT;
        }
        return value > RemoteDefaults.AUDIT_PAGE_SIZE_MAX
                ? RemoteDefaults.AUDIT_PAGE_SIZE_MAX : (int) value;
    }

    private static int size(JsonObject data) {
        return RemoteJson.write(data).getBytes(StandardCharsets.UTF_8).length;
    }

    /**
     * Shared by the periodic status report and the {@code status} RPC.
     */
    @Override
    public Supplier<JsonObject> statusSupplier() {
        return this::statusSummary;
    }

    private JsonObject statusSummary() {
        StatusSnapshot snapshot = operations.statusSnapshot();
        List<BindingDiagnostics.Issue> issues = operations.bindingIssues();
        long warnings = issues.stream()
                .filter(issue -> issue.severity() == BindingDiagnostics.Severity.WARNING)
                .count();
        JsonObject data = RemoteJson.object();
        data.addProperty("onlinePlayers", operations.onlinePlayerCount());
        data.addProperty("servers", snapshot.getServerOnline());
        data.addProperty("offlineServers", snapshot.getServerOffline());
        data.addProperty("declaredServers", snapshot.getServerBound());
        data.addProperty("registeredServers", snapshot.getRegisteredServers().size());
        data.addProperty("unboundServers", snapshot.getUnboundServers().size());
        data.addProperty("channels", snapshot.getChannelCount());
        data.addProperty("broadcasts", snapshot.getBroadcastMessageTotal());
        data.addProperty("bindingIssues", issues.size());
        data.addProperty("bindingWarnings", warnings);
        data.addProperty("protocolVersion", RemoteDefaults.PROTOCOL_VERSION);
        data.addProperty("pluginVersion", pluginVersion);
        data.add("capabilities", capabilities());
        if (auditLog != null) {
            auditLog.appendTo(data);
        }
        return data;
    }

    private JsonArray capabilities() {
        JsonArray list = new JsonArray();
        for (RemoteCapability capability : RemoteCapability.values()) {
            JsonObject item = new JsonObject();
            item.addProperty("method", capability.method());
            item.addProperty("requiresConfirmation", capability.requiresConfirmation());
            list.add(item);
        }
        return list;
    }

    /**
     * Page through the persisted remote-command audit log. The response is trimmed from the tail
     * to fit the outbox payload budget; {@code returned} and {@code truncated} let the caller
     * detect a short page and retry with a smaller {@code pageSize}.
     */
    private JsonObject queryAuditLog(JsonObject params) {
        int page = clampPage(RemoteJson.number(params, "page", 1L));
        int pageSize = clampPageSize(RemoteJson.number(params, "pageSize",
                RemoteDefaults.AUDIT_PAGE_SIZE_DEFAULT));
        PageRequest request = PageRequest.of(page, pageSize);
        PageResult<RemoteAuditLog.Entry> result = auditLog == null
                ? new PageResult<>(request.page(), request.pageSize(), 0L, List.of())
                : auditLog.page(request);

        JsonObject data = RemoteJson.object();
        data.addProperty("page", result.page());
        data.addProperty("pageSize", result.pageSize());
        data.addProperty("total", result.total());
        data.addProperty("totalPages", result.totalPages());
        JsonArray items = new JsonArray();
        for (RemoteAuditLog.Entry entry : result.items()) {
            items.add(RemoteAuditLog.toJson(entry));
        }
        data.add("items", items);

        int available = items.size();
        while (true) {
            data.addProperty("returned", items.size());
            if (items.size() < available) {
                data.addProperty("truncated", true);
            } else {
                data.remove("truncated");
            }
            if (items.size() == 0 || size(data) <= RemoteDefaults.AUDIT_RESPONSE_LIMIT_BYTES) {
                break;
            }
            items.remove(items.size() - 1);
        }
        return data;
    }

    @Override
    public JsonObject execute(String method, JsonObject params) throws Exception {
        RemoteCapability capability = RemoteCapability.fromMethod(method)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported RPC method: " + method));
        Action action = actions.get(capability);
        if (action == null) {
            throw new IllegalStateException("No handler registered for RPC method: " + method);
        }
        return action.execute(params == null ? RemoteJson.object() : params);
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
        try {
            return future.get(RemoteDefaults.RPC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Exception cause) {
                throw cause;
            }
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw e;
        }
    }

    @FunctionalInterface
    private interface Action {
        JsonObject execute(JsonObject params) throws Exception;
    }
}
