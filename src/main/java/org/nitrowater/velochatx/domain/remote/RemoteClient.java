package org.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.nitrowater.waterapi.domain.logger.LoggerService;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Orchestrates heartbeat, viewer-gated status, the command SSE stream and the result outbox.
 * <p>
 * One dedicated worker serializes heartbeat/status/result HTTP calls, one blocking thread owns
 * SSE, and RPC handlers are dispatched to a separate small pool so a slow command never stalls
 * the read loop. Reconnects are immediate on EOF; error paths use bounded backoff.
 * </p>
 */
public final class RemoteClient {

    private static final long LOOP_TICK_MS = 1_000L;
    private static final long MAX_SSE_BACKOFF_MS = 30_000L;
    private static final long RPC_TIMEOUT_SECONDS = 10L;

    private final RemoteCredentialService credentials;
    private final RemoteTransport transport;
    private final RemoteResultOutbox outbox;
    private final RpcRegistry rpc;
    private final LoggerService logger;
    private final Supplier<JsonObject> statusSupplier;
    private final RemoteStateMachine state = new RemoteStateMachine();

    private final String bootId = UUID.randomUUID().toString();
    private final long startTime = System.currentTimeMillis();
    private final String pluginVersion;
    private final String proxyVersion;
    private final ExecutorService worker;
    private final ExecutorService rpcPool;

    private volatile Thread sseThread;
    private volatile SseConnection activeSse;
    private volatile boolean reconnectRequested;
    private volatile boolean running;
    private volatile IOException lastNetworkError;

    public RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                        RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                        Supplier<JsonObject> statusSupplier, String pluginVersion, String proxyVersion) {
        this(credentials, transport, outbox, rpc, logger, statusSupplier, pluginVersion, proxyVersion,
                Executors.newSingleThreadExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "velochatx-remote-worker");
                    thread.setDaemon(true);
                    return thread;
                }),
                Executors.newCachedThreadPool(runnable -> {
                    Thread thread = new Thread(runnable, "velochatx-remote-rpc");
                    thread.setDaemon(true);
                    return thread;
                }));
    }

    /** Constructor for tests: inject executors and drive the lifecycle methods directly. */
    RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                 RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                 Supplier<JsonObject> statusSupplier, String pluginVersion, String proxyVersion,
                 ExecutorService worker, ExecutorService rpcPool) {
        this.credentials = credentials;
        this.transport = transport;
        this.outbox = outbox;
        this.rpc = rpc;
        this.logger = logger;
        this.statusSupplier = statusSupplier;
        this.pluginVersion = pluginVersion == null ? "unknown" : pluginVersion;
        this.proxyVersion = proxyVersion == null ? "unknown" : proxyVersion;
        this.worker = worker;
        this.rpcPool = rpcPool;
    }

    public boolean isRunning() {
        return running;
    }

    /** Test hook: drive the lifecycle methods directly without background threads. */
    void forceRunning(boolean value) {
        running = value;
    }

    public RemoteStateMachine state() {
        return state;
    }

    /** Start (or resume after {@code disconnect}) when config and credential allow it. */
    public void start() {
        if (running) {
            return;
        }
        if (!credentials.enabled() || !credentials.hasKey()) {
            logger.warning("Remote monitoring is disabled (remote.enable=false or no api key).");
            return;
        }
        state.resume();
        running = true;
        worker.execute(this::workLoop);
        Thread stream = new Thread(this::sseLoop, "velochatx-remote-sse");
        stream.setDaemon(true);
        sseThread = stream;
        stream.start();
        logger.info("Remote monitoring connecting as " + credentials.maskedKey()
                + " / instance " + credentials.instanceId().orElse("<none>"));
    }

    /** Stop outbound traffic without shutting the executors down; {@link #start()} can resume. */
    public void pause() {
        if (!running) {
            return;
        }
        running = false;
        Thread stream = sseThread;
        if (stream != null) {
            stream.interrupt();
        }
        closeActiveSse();
        credentials.markStatus("DISCONNECTED");
        logger.info("Remote monitoring disconnected.");
    }

    /** Final shutdown: stop loops, flush the outbox, then release executors. */
    public void stop() {
        pause();
        flushOutbox();
        worker.shutdownNow();
        rpcPool.shutdownNow();
    }

    // ---------- worker loop ----------

    private void workLoop() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                heartbeatOnce();
                reportStatusOnce();
                flushOutbox();
            } catch (RuntimeException e) {
                logger.warning("Remote worker tick failed: " + e.getMessage(), e);
            }
            try {
                Thread.sleep(LOOP_TICK_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    /** One bounded heartbeat. Public for tests and for the CLI's explicit reconnect. */
    public void heartbeatOnce() {
        long now = System.currentTimeMillis();
        if (!running || !credentials.hasKey() || !state.heartbeatDue(now)) {
            return;
        }
        String instanceId = credentials.instanceId().orElse("");
        if (instanceId.isEmpty()) {
            logger.warning("Remote monitoring has no instance id; refusing to heartbeat.");
            return;
        }
        RemoteDto.HeartbeatReq request = new RemoteDto.HeartbeatReq(
                1, instanceId, bootId, state.nextHeartbeatSeq(), startTime,
                pluginVersion, proxyVersion);
        try {
            JsonObject data = transport.post("/heartbeat", request);
            state.acceptHeartbeat(data, credentials.reportInterval());
            credentials.updateDisplayName(RemoteJson.string(data, "displayName", ""));
            credentials.markStatus("CONNECTED");
            lastNetworkError = null;
            state.clearConflict();
            state.clearNotFound();
            state.heartbeatSent(System.currentTimeMillis(), credentials.heartbeatInterval());
        } catch (RemoteApiException e) {
            handleError(e, false);
            if (e.is(RemoteCodes.NOT_FOUND)) {
                state.heartbeatSent(System.currentTimeMillis(), credentials.heartbeatInterval());
            }
        } catch (IOException e) {
            lastNetworkError = e;
            credentials.markStatus("RECONNECTING");
            state.heartbeatSent(System.currentTimeMillis(), credentials.heartbeatInterval());
        }
    }

    /** One status report; the viewers gate lives in {@link RemoteStateMachine#statusDue(long)}. */
    public void reportStatusOnce() {
        long now = System.currentTimeMillis();
        if (!running || !credentials.hasKey() || !state.statusDue(now)) {
            return;
        }
        JsonObject data = fit(statusSupplier.get(), credentials.payloadLimit());
        RemoteDto.StatusReq request = new RemoteDto.StatusReq(
                1, credentials.instanceId().orElse(""), state.nextStatusSeq(), now, data);
        try {
            transport.post("/status", request);
            state.statusSent(System.currentTimeMillis());
        } catch (RemoteApiException e) {
            handleError(e, true);
            if (e.is(RemoteCodes.BAD_PROTOCOL)) {
                state.statusSent(System.currentTimeMillis());
            }
        } catch (IOException e) {
            lastNetworkError = e;
            state.statusSent(System.currentTimeMillis());
        }
    }

    /** Shrink a status payload to N's UTF-8 limit, keeping the highest-value scalar fields. */
    static JsonObject fit(JsonObject source, int limit) {
        if (source == null) {
            return RemoteJson.object();
        }
        if (size(source) <= limit) {
            return source;
        }
        JsonObject compact = RemoteJson.object();
        for (String key : List.of("onlinePlayers", "online", "servers", "serverOnline", "channels", "broadcasts")) {
            var value = source.get(key);
            if (value != null && value.isJsonPrimitive()) {
                compact.add(key, value);
            }
        }
        if (size(compact) <= limit) {
            return compact;
        }
        JsonObject minimal = RemoteJson.object();
        var players = source.get("onlinePlayers");
        if (players != null && players.isJsonPrimitive()) {
            minimal.add("onlinePlayers", players);
        }
        return minimal;
    }

    private static int size(JsonObject data) {
        return RemoteJson.write(data).getBytes(StandardCharsets.UTF_8).length;
    }

    // ---------- SSE ----------

    private void sseLoop() {
        long backoff = 0L;
        while (running && !Thread.currentThread().isInterrupted()) {
            boolean reconnectNow = reconnectRequested;
            reconnectRequested = false;
            SseConnection connection = null;
            try {
                String instanceId = credentials.instanceId().orElse("");
                if (!credentials.hasKey() || instanceId.isEmpty() || state.isHalted()) {
                    Thread.sleep(LOOP_TICK_MS);
                    continue;
                }
                connection = transport.openSse(instanceId, state.lastEventId());
                activeSse = connection;
                backoff = 0L;
                SseReader reader = new SseReader(connection.reader(), state.lastEventId());
                reader.readLoop(frame -> {
                    if (frame.event().isEmpty() || "command".equals(frame.event())) {
                        try {
                            handleCommand(SseReader.parseCommand(frame.data()));
                        } catch (RuntimeException e) {
                            logger.warning("Malformed command frame ignored: " + e.getMessage());
                        }
                    }
                    state.setLastEventId(reader.lastEventId());
                    return true;
                });
                state.setLastEventId(reader.lastEventId());
            } catch (RemoteApiException e) {
                handleError(e, true);
                backoff = backoff == 0 ? 1_000L : Math.min(MAX_SSE_BACKOFF_MS, backoff * 2);
            } catch (IOException e) {
                lastNetworkError = e;
                credentials.markStatus("RECONNECTING");
                backoff = backoff == 0 ? 500L : Math.min(MAX_SSE_BACKOFF_MS, backoff * 2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } finally {
                if (connection != null) {
                    if (activeSse == connection) {
                        activeSse = null;
                    }
                    try {
                        connection.close();
                    } catch (IOException ignored) {
                        // socket is already gone
                    }
                }
            }
            // A 409 rotated the UUID: reconnect immediately with the new identity instead of
            // sleeping off the read error caused by closing the old stream.
            if (backoff > 0 && !reconnectNow && !reconnectRequested) {
                try {
                    Thread.sleep(backoff);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private void closeActiveSse() {
        SseConnection connection = activeSse;
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (IOException ignored) {
            // socket is already gone
        }
    }

    // ---------- commands / results ----------

    /** Execute a whitelisted command idempotently, persist the result, then upload it. */
    public void handleCommand(RemoteDto.CommandFrame frame) {
        if (frame == null || frame.commandId().isEmpty()) {
            return;
        }
        if (!state.rememberCommand(frame.commandId())) {
            return; // replay after reconnect: already executed
        }
        RpcOutcome outcome;
        Future<RpcOutcome> future = rpcPool.submit(() -> rpc.dispatch(frame.method(), frame.params()));
        try {
            outcome = future.get(RPC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            outcome = RpcOutcome.timeout();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            outcome = RpcOutcome.error("interrupted");
        } catch (Exception e) {
            future.cancel(true);
            outcome = RpcOutcome.error(e.getMessage());
        }
        RemoteDto.CommandResultReq result = new RemoteDto.CommandResultReq(
                frame.commandId(), outcome.result(), outcome.data(), outcome.error());
        try {
            outbox.enqueue(result);
            outbox.trim(credentials.queueLimit());
        } catch (RuntimeException e) {
            logger.warning("Failed to persist remote command result: " + e.getMessage(), e);
            return;
        }
        flushOutbox();
    }

    /** Upload acknowledged outbox rows; failures stay queued for the next tick. */
    public void flushOutbox() {
        List<RemoteResultOutbox.QueuedResult> batch;
        try {
            batch = outbox.drain();
        } catch (RuntimeException e) {
            logger.warning("Failed to read remote result outbox: " + e.getMessage());
            return;
        }
        for (RemoteResultOutbox.QueuedResult item : batch) {
            if (state.isHalted()) {
                return;
            }
            try {
                String path = "/commands/"
                        + URLEncoder.encode(item.result().commandId(), StandardCharsets.UTF_8) + "/result";
                transport.post(path, item.result());
                outbox.delete(item.id());
            } catch (RemoteApiException e) {
                handleError(e, false);
                return;
            } catch (IOException e) {
                lastNetworkError = e;
                return;
            } catch (RuntimeException e) {
                logger.warning("Failed to update remote result outbox: " + e.getMessage());
                return;
            }
        }
    }

    // ---------- error mapping ----------

    private void handleError(RemoteApiException error, boolean fromSse) {
        String code = error.code() == null ? "" : error.code();
        switch (code) {
            case RemoteCodes.UNAUTHORIZED -> {
                state.halt("api key rejected (401)");
                credentials.markStatus("REVOKED");
                logger.warning("Remote monitoring stopped: api key unauthorized. "
                        + "Check the key in N; it was neither cleared nor rotated locally.");
            }
            case RemoteCodes.FORBIDDEN -> {
                state.halt("missing scope (403)");
                logger.warning("Remote monitoring stopped: " + error.describe()
                        + ". Reissue the key with telemetry/rpc scopes.");
            }
            case RemoteCodes.LIMIT_EXCEEDED -> {
                state.halt("instance limit exceeded (3)");
                logger.warning("Remote monitoring stopped: this key already has 3 instances. "
                        + "Remove one in N's instance page, then reconnect.");
            }
            case RemoteCodes.CONFLICT -> {
                if (state.noteConflict() >= 3) {
                    state.halt("repeated instance conflicts (409)");
                    logger.warning("Remote monitoring stopped after 3 clone conflicts; keeping UUID "
                            + credentials.instanceId().orElse("<none>") + " unchanged.");
                    return;
                }
                if (credentials.rotateInstanceId()) {
                    logger.warning("Clone detected (409): rotated instance id to "
                            + credentials.instanceId().orElse("<none>") + " and reconnecting.");
                    reconnectRequested = true;
                    closeActiveSse();
                } else {
                    logger.warning("Clone detected (409) but H2 refused the UUID update; "
                            + "keeping the old instance id to avoid drift.");
                }
            }
            case RemoteCodes.RATE_LIMITED -> state.rateLimited(!fromSse);
            case RemoteCodes.BAD_PROTOCOL -> logger.warning("Remote protocol rejected: " + error.describe());
            case RemoteCodes.NOT_FOUND -> {
                if (state.noteNotFound() >= 3) {
                    logger.warning("Instance is still unregistered after 3 heartbeats: " + error.describe());
                }
            }
            default -> logger.warning("Remote request failed: " + error.describe());
        }
    }

    public RemoteStatusInfo statusInfo() {
        return new RemoteStatusInfo(
                credentials.enabled(),
                running && !state.isHalted() && "CONNECTED".equals(credentials.status()),
                credentials.maskedKey(),
                credentials.instanceId().orElse("<none>"),
                credentials.displayName(),
                credentials.status(),
                state.viewers(),
                state.reportIntervalMs(),
                state.lastEventId(),
                state.haltReason(),
                outbox.count(),
                lastNetworkError == null ? "" : lastNetworkError.getClass().getSimpleName());
    }

    public record RemoteStatusInfo(boolean configured, boolean connected, String key, String instanceId,
                                   String displayName, String connectionState, int viewers,
                                   int reportIntervalMs, String lastEventId, String haltReason,
                                   int queuedResults, String lastNetworkError) {
    }
}
