package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.audit.RemoteAuditLog;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.queue.RemoteResultOutbox;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcOutcome;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import cn.nitrowater.velochatx.domain.remote.transport.RemoteTransport;
import cn.nitrowater.velochatx.domain.remote.transport.SseConnection;
import cn.nitrowater.velochatx.domain.remote.transport.SseReader;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Function;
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

    /**
     * The server validates diagnostic version fields with {@code @Size(max = 64)}.
     */
    private static final int MAX_VERSION_LENGTH = 64;

    private static final long LOOP_TICK_MS = 1_000L;
    private static final long MAX_SSE_BACKOFF_MS = 30_000L;
    /**
     * Highest-value scalar fields, kept in order when a status payload must be shrunk.
     */
    private static final List<String> STATUS_PRIORITY_SCALARS = List.of(
            "onlinePlayers", "online", "servers", "serverOnline", "offlineServers",
            "declaredServers", "registeredServers", "unboundServers",
            "channels", "broadcasts", "bindingIssues", "bindingWarnings",
            "protocolVersion", "pluginVersion");
    /**
     * Composite/enriched status fields appended only while the UTF-8 budget still allows.
     */
    private static final List<String> STATUS_OPTIONAL_FIELDS = List.of(
            "capabilities", "lastCommandResult", "recentCommandResults");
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
    private final Function<VeloChatXSystemMessage, String> messageRenderer;
    private final RemoteAuditLog auditLog;
    /**
     * Test-only payload cap override; <= 0 uses the protocol default.
     */
    private final int payloadLimitOverride;
    private ExecutorService worker;
    private ExecutorService rpcPool;
    private volatile Thread sseThread;
    private volatile SseConnection activeSse;
    private volatile boolean reconnectRequested;
    private volatile boolean running;
    /**
     * A site-wide shutdown is reported once per connection attempt, not once per request path.
     */
    private volatile boolean siteDisabledNotified;
    /**
     * A transport outage warns once when it starts instead of on every retry tick.
     */
    private volatile boolean transportDegraded;

    public RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                        RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                        Supplier<JsonObject> statusSupplier, String pluginVersion, String proxyVersion,
                        Function<VeloChatXSystemMessage, String> messageRenderer) {
        this(credentials, transport, outbox, rpc, logger, statusSupplier, pluginVersion, proxyVersion,
                messageRenderer, null);
    }

    public RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                        RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                        Supplier<JsonObject> statusSupplier, String pluginVersion, String proxyVersion,
                        Function<VeloChatXSystemMessage, String> messageRenderer, RemoteAuditLog auditLog) {
        this(credentials, transport, outbox, rpc, logger, statusSupplier, pluginVersion, proxyVersion,
                messageRenderer, -1, null, null, auditLog);
    }

    /**
     * Constructor for tests: inject executors and drive the lifecycle methods directly.
     */
    RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                 RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                 Supplier<JsonObject> statusSupplier, String pluginVersion, String proxyVersion,
                 Function<VeloChatXSystemMessage, String> messageRenderer, int payloadLimitOverride,
                 ExecutorService worker, ExecutorService rpcPool) {
        this(credentials, transport, outbox, rpc, logger, statusSupplier, pluginVersion, proxyVersion,
                messageRenderer, payloadLimitOverride, worker, rpcPool, null);
    }

    RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                 RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                 Supplier<JsonObject> statusSupplier, String pluginVersion, String proxyVersion,
                 Function<VeloChatXSystemMessage, String> messageRenderer, int payloadLimitOverride,
                 ExecutorService worker, ExecutorService rpcPool, RemoteAuditLog auditLog) {
        this.credentials = credentials;
        this.transport = transport;
        this.outbox = outbox;
        this.rpc = rpc;
        this.logger = logger;
        this.statusSupplier = statusSupplier;
// Clamp versions to the server's 64-char limit (ProxyServer#getVersion can be longer).
        this.pluginVersion = clampVersion(pluginVersion);
        this.proxyVersion = clampVersion(proxyVersion);
        this.messageRenderer = messageRenderer == null ? template -> template.getKey() : messageRenderer;
        this.auditLog = auditLog;
        this.payloadLimitOverride = payloadLimitOverride;
        this.worker = worker;
        this.rpcPool = rpcPool;
    }

    private static ExecutorService workerExecutor() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "velochatx-remote-worker");
            thread.setDaemon(true);
            return thread;
        });
    }

    private static ExecutorService rpcExecutor() {
        return Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "velochatx-remote-rpc");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Trim to the server's 64-char limit; never emit an empty or oversized diagnostic field.
     */
    public static String clampVersion(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_VERSION_LENGTH ? trimmed.substring(0, MAX_VERSION_LENGTH) : trimmed;
    }

    /**
     * Shrink a status payload to N's UTF-8 limit, keeping high-value scalars before metadata.
     */
    static JsonObject fit(JsonObject source, int limit) {
        if (source == null) {
            return RemoteJson.object();
        }
        if (size(source) <= limit) {
            return source;
        }
        JsonObject compact = RemoteJson.object();
        for (String key : STATUS_PRIORITY_SCALARS) {
            var value = source.get(key);
            if (value != null && value.isJsonPrimitive()) {
                compact.add(key, value);
            }
        }
        if (size(compact) > limit) {
            JsonObject minimal = RemoteJson.object();
            var players = source.get("onlinePlayers");
            if (players != null && players.isJsonPrimitive()) {
                minimal.add("onlinePlayers", players);
            }
            return minimal;
        }
        for (String key : STATUS_OPTIONAL_FIELDS) {
            var value = source.get(key);
            if (value == null) {
                continue;
            }
            JsonObject candidate = compact.deepCopy();
            candidate.add(key, value);
            if (size(candidate) <= limit) {
                compact = candidate;
            }
        }
        return compact;
    }

    private static int size(JsonObject data) {
        return RemoteJson.write(data).getBytes(StandardCharsets.UTF_8).length;
    }

    private static void closeQuietly(SseConnection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (IOException ignored) {
            // socket is already gone
        }
    }

    /**
     * 5xx and offline/upstream failures are transient: retry with backoff, never give up.
     */
    private static boolean isTransient(RemoteApiException error) {
        String code = error.code() == null ? "" : error.code();
        return error.status() >= 500 || RemoteCodes.OFFLINE.equals(code) || code.startsWith("http_5");
    }

    /**
     * Create the background executors. Idempotent; injected test executors are kept.
     */
    public void init() {
        if (worker == null) {
            worker = workerExecutor();
        }
        if (rpcPool == null) {
            rpcPool = rpcExecutor();
        }
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * Test hook: drive the lifecycle methods directly without background threads.
     */
    void forceRunning(boolean value) {
        running = value;
    }

    // ---------- worker loop ----------

    public RemoteStateMachine state() {
        return state;
    }

    /**
     * Start (or resume after {@code disconnect}) when config and credential allow it.
     */
    public void start() {
        if (running) {
            if (state.isHalted()) {
// start() re-arms a client halted by a fatal rejection (remote connect / fresh set).
                state.resume();
                siteDisabledNotified = false;
                transportDegraded = false;
                reconnectRequested = true;
                logger.info("Remote monitoring reconnecting as " + credentials.maskedKey()
                        + " / instance " + credentials.instanceId().orElse("<none>"));
            }
            return;
        }
        boolean disabled = !credentials.enabled();
        boolean missingKey = !credentials.hasKey();
        boolean missingEndpoint = credentials.endpoint().isEmpty();
        String reasons = disabledReasons(disabled, missingKey, missingEndpoint);
        if (!reasons.isEmpty()) {
            logger.info(renderDisabledMessage(reasons));
            if (!disabled && missingKey) {
                logger.info(messageRenderer.apply(VeloChatXSystemMessage.REMOTE_KEY_HINT));
            }
            return;
        }
        init();
        state.resume();
        siteDisabledNotified = false;
        transportDegraded = false;
        running = true;
        worker.execute(this::workLoop);
        Thread stream = new Thread(this::sseLoop, "velochatx-remote-sse");
        stream.setDaemon(true);
        sseThread = stream;
        stream.start();
        logger.info("Remote monitoring connecting as " + credentials.maskedKey()
                + " / instance " + credentials.instanceId().orElse("<none>"));
        logger.debug("Remote client started: endpoint={0}, key={1}, instance={2}, "
                        + "heartbeatInterval={3}ms, reportInterval={4}ms, payloadLimit={5}",
                credentials.endpoint(), credentials.maskedKey(), credentials.instanceId().orElse("<none>"),
                RemoteDefaults.HEARTBEAT_INTERVAL_MS, RemoteDefaults.REPORT_INTERVAL_MS,
                payloadLimitOverride > 0 ? payloadLimitOverride : RemoteDefaults.PAYLOAD_LIMIT_BYTES);
    }

    /**
     * Collect every condition that prevents a connection, in a stable order. Keeping this as a
     * short reason code makes the otherwise generic "off" log self-explanatory.
     */
    private String disabledReasons(boolean disabled, boolean missingKey, boolean missingEndpoint) {
        List<String> reasons = new ArrayList<>();
        if (disabled) {
            reasons.add("DISABLE");
        }
        if (missingKey) {
            reasons.add("KEY_EMPTY");
        }
        if (missingEndpoint) {
            reasons.add("NO_ENDPOINT");
        }
        return String.join("/", reasons);
    }

    private String renderDisabledMessage(String reasons) {
        String message = messageRenderer.apply(VeloChatXSystemMessage.REMOTE_DISABLED_INFO);
        try {
            return String.format(message, reasons);
        } catch (java.util.IllegalFormatException e) {
            return message + " (" + reasons + ")";
        }
    }

    /**
     * Stop outbound traffic without shutting the executors down; {@link #start()} can resume.
     */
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
        transportDegraded = false;
        logger.info("Remote monitoring disconnected.");
    }

    /**
     * Final shutdown: stop loops, flush the outbox, then release executors.
     */
    public void stop() {
        pause();
        flushOutbox();
        if (worker != null) {
            worker.shutdownNow();
        }
        if (rpcPool != null) {
            rpcPool.shutdownNow();
        }
    }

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

    // ---------- SSE ----------

    /**
     * One bounded heartbeat. The worker loop calls it on each tick; tests call it directly.
     */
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
        long seq = state.nextHeartbeatSeq();
        RemoteDto.HeartbeatReq request = new RemoteDto.HeartbeatReq(
                RemoteDefaults.PROTOCOL_VERSION, instanceId, bootId, seq, startTime, pluginVersion, proxyVersion);
        logger.debug("Remote heartbeat #{0} sending: instance={1}, plugin={2}, proxy={3}",
                seq, instanceId, pluginVersion, proxyVersion);
        try {
            JsonObject data = transport.post("/heartbeat", request);
            state.acceptHeartbeat(data, RemoteDefaults.REPORT_INTERVAL_MS);
            credentials.updateDisplayName(RemoteJson.string(data, "displayName", ""));
            credentials.markStatus("CONNECTED");
            transportDegraded = false;
            state.clearConflict();
            state.clearNotFound();
            state.heartbeatSent(System.currentTimeMillis(), RemoteDefaults.HEARTBEAT_INTERVAL_MS);
            logger.debug("Remote heartbeat #{0} ok: viewers={1}, interval={2}ms, state={3}, displayName={4}",
                    seq, RemoteJson.number(data, "viewers", 0),
                    RemoteJson.number(data, "reportIntervalMs", 0),
                    RemoteJson.string(data, "instanceState", ""),
                    RemoteJson.string(data, "displayName", ""));
        } catch (RemoteApiException e) {
            logger.debug("Remote heartbeat #{0} rejected: {1}", seq, e.describe());
            handleError(e, false);
// Push the schedule out on every rejection so unknown errors do not retry every tick.
            if (!e.is(RemoteCodes.RATE_LIMITED)) {
                state.heartbeatSent(System.currentTimeMillis(), RemoteDefaults.HEARTBEAT_INTERVAL_MS);
            }
        } catch (IOException e) {
            logger.debug("Remote heartbeat #{0} network error: {1}", seq, e.toString());
            noteTransportFailure("heartbeat: " + e.getMessage());
            state.heartbeatSent(System.currentTimeMillis(), RemoteDefaults.HEARTBEAT_INTERVAL_MS);
        }
    }

    /**
     * One status report; the viewers gate lives in {@link RemoteStateMachine#statusDue(long)}.
     */
    public void reportStatusOnce() {
        long now = System.currentTimeMillis();
        if (!running || !credentials.hasKey() || !state.statusDue(now)) {
            return;
        }
        int payloadLimit = payloadLimitOverride > 0 ? payloadLimitOverride : RemoteDefaults.PAYLOAD_LIMIT_BYTES;
        JsonObject data = fit(statusSupplier.get(), payloadLimit);
        String instanceId = credentials.instanceId().orElse("");
        long seq = state.nextStatusSeq();
        RemoteDto.StatusReq request =
                new RemoteDto.StatusReq(RemoteDefaults.PROTOCOL_VERSION, instanceId, seq, now, data);
        logger.debug("Remote status #{0} sending: instance={1}, bytes={2}, data={3}",
                seq, instanceId, size(data), RemoteJson.write(data));
        try {
            transport.post("/status", request);
            state.statusSent(System.currentTimeMillis());
            logger.debug("Remote status #{0} ok", seq);
        } catch (RemoteApiException e) {
            logger.debug("Remote status #{0} rejected: {1}", seq, e.describe());
            handleError(e, true);
            if (!e.is(RemoteCodes.RATE_LIMITED)) {
                state.statusSent(System.currentTimeMillis());
            }
        } catch (IOException e) {
            noteTransportFailure("status: " + e.getMessage());
            state.statusSent(System.currentTimeMillis());
        }
    }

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
                logger.debug("Remote SSE connected: instance={0}, lastEventId={1}",
                        instanceId, state.lastEventId());
                SseReader reader = new SseReader(connection.reader(), state.lastEventId());
                reader.readLoop(frame -> {
                    logger.debug("Remote SSE frame: event={0}, lastEventId={1}, data={2}",
                            frame.event(), reader.lastEventId(), frame.data());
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
                noteTransportFailure("command stream: " + e.getMessage());
                backoff = backoff == 0 ? 500L : Math.min(MAX_SSE_BACKOFF_MS, backoff * 2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } finally {
                if (connection != null) {
                    if (activeSse == connection) {
                        activeSse = null;
                    }
                    closeQuietly(connection);
                }
            }
// 409 rotated the UUID: reconnect immediately with the new identity.
            if (backoff > 0 && !reconnectNow && !reconnectRequested) {
                logger.debug("Remote SSE reconnecting in {0}ms", backoff);
                try {
                    Thread.sleep(backoff);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    // ---------- commands / results ----------

    private void closeActiveSse() {
        closeQuietly(activeSse);
    }

    /**
     * Execute an explicit RPC command idempotently, audit it, persist the result, then upload it.
     */
    public void handleCommand(RemoteDto.CommandFrame frame) {
        if (frame == null || frame.commandId().isEmpty()) {
            return;
        }
        if (!state.rememberCommand(frame.commandId())) {
            return; // replay after reconnect: already executed
        }
        JsonObject params = frame.params() == null ? RemoteJson.object() : frame.params();
        logger.debug("Remote command received: id={0}, event={1}, method={2}, params={3}, issuedAt={4}",
                frame.commandId(), frame.eventId(), frame.method(), RemoteJson.write(params), frame.issuedAt());
        RpcOutcome outcome;
        Future<RpcOutcome> future = rpcPool.submit(() -> rpc.dispatch(frame.method(), params));
        try {
            outcome = future.get(RemoteDefaults.RPC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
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
        logger.debug("Remote command {0} finished: method={1}, result={2}, data={3}, error={4}",
                frame.commandId(), frame.method(), outcome.result(),
                RemoteJson.write(outcome.data() == null ? RemoteJson.object() : outcome.data()),
                outcome.error());
        if (auditLog != null) {
            try {
                auditLog.record(new RemoteAuditLog.Entry(frame.commandId(), frame.method(),
                        outcome.result(), outcome.error(), System.currentTimeMillis()));
            } catch (RuntimeException e) {
                logger.warning("Failed to persist remote audit entry: " + e.getMessage());
            }
        }
        RemoteDto.CommandResultReq result = new RemoteDto.CommandResultReq(
                frame.commandId(), outcome.result(), outcome.data(), outcome.error());
        try {
            outbox.enqueue(result);
            outbox.trim(RemoteDefaults.QUEUE_LIMIT);
        } catch (RuntimeException e) {
            logger.warning("Failed to persist remote command result: " + e.getMessage(), e);
            return;
        }
        flushOutbox();
    }

    // ---------- error mapping ----------

    /**
     * Upload acknowledged outbox rows; failures stay queued for the next tick.
     */
    public void flushOutbox() {
        List<RemoteResultOutbox.QueuedResult> batch;
        try {
            batch = outbox.drain();
        } catch (RuntimeException e) {
            logger.warning("Failed to read remote result outbox: " + e.getMessage());
            return;
        }
        if (!batch.isEmpty()) {
            logger.debug("Remote outbox flush: {0} row(s) queued", batch.size());
        }
        for (RemoteResultOutbox.QueuedResult item : batch) {
            if (state.isHalted()) {
                return;
            }
            try {
                String path = "/commands/"
                        + URLEncoder.encode(item.result().commandId(), StandardCharsets.UTF_8) + "/result";
                logger.debug("Remote result uploading: id={0}, command={1}, result={2}, error={3}",
                        item.id(), item.result().commandId(), item.result().result(), item.result().error());
                transport.post(path, item.result());
                outbox.delete(item.id());
                logger.debug("Remote result acknowledged: command={0}", item.result().commandId());
            } catch (RemoteApiException e) {
                handleError(e, false);
                return;
            } catch (IOException e) {
                noteTransportFailure("result upload: " + e.getMessage());
                return;
            } catch (RuntimeException e) {
                logger.warning("Failed to update remote result outbox: " + e.getMessage());
                return;
            }
        }
    }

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
            case RemoteCodes.DISABLED -> {
// Site kill switch rejects all requests; halt the state machine, local retries cannot help.
                state.halt("NitroWater integration disabled (503)");
                credentials.markStatus("DISCONNECTED");
                if (!siteDisabledNotified) {
                    siteDisabledNotified = true;
                    logger.warning(messageRenderer.apply(VeloChatXSystemMessage.REMOTE_SITE_DISABLED));
                }
            }
            case RemoteCodes.CONFLICT -> {
                state.noteConflict();
                if (state.conflictLimitReached()) {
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
                state.noteNotFound();
                if (state.notFoundLimitReached()) {
                    logger.warning("Instance is still unregistered after 3 heartbeats: " + error.describe());
                }
            }
            default -> {
                if (isTransient(error)) {
// 5xx/offline failures are recoverable: retry quietly and warn once per outage.
                    noteTransportFailure(error.describe());
                } else {
                    logger.warning("Remote request failed: " + error.describe());
                }
            }
        }
    }

    /**
     * Mark the connection degraded and warn exactly once per outage, at non-debug level so an
     * operator notices. Later failures log at debug; a successful heartbeat clears the flag.
     */
    private void noteTransportFailure(String detail) {
        credentials.markStatus("RECONNECTING");
        if (transportDegraded) {
            logger.debug("Remote still unreachable: {0}", detail);
            return;
        }
        transportDegraded = true;
        logger.warning("Remote connection lost (" + detail + "). Retrying in the background; "
                + "run `vcx remote connect` to retry immediately.");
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
                outbox.count());
    }

    public record RemoteStatusInfo(boolean configured, boolean connected, String key, String instanceId,
                                   String displayName, String connectionState, int viewers,
                                   int reportIntervalMs, String lastEventId, String haltReason,
                                   int queuedResults) {
    }
}
