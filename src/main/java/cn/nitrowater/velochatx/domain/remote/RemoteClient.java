package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.credential.RemoteConnectionStatus;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteCodes;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDefaults;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.velochatx.domain.remote.queue.RemoteResultOutbox;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import cn.nitrowater.velochatx.domain.remote.transport.RemoteTransport;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import lombok.Getter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * Orchestrates the NitroWater platform entry: heartbeat registration, the command SSE stream
 * and the result outbox. Lifecycle, heartbeat and status stay here; SSE ownership, command
 * execution and failure policy live in the small collaborators this class wires together.
 */
public final class RemoteClient {

    private static final long LOOP_TICK_MS = 1_000L;
    private final RemoteCredentialService credentials;
    private final RemoteTransport transport;
    private final RemoteResultOutbox outbox;
    private final LoggerService logger;
    private final RemoteStateMachine state = new RemoteStateMachine();
    private final String bootId = UUID.randomUUID().toString();
    private final long startTime = System.currentTimeMillis();
    private final String pluginVersion;
    private final String proxyVersion;
    private final Function<VeloChatXSystemMessage, String> messageRenderer;
    private final RemoteFailureHandler failureHandler;
    private final RemoteCommandProcessor commandProcessor;
    private final RemoteSseWorker sseWorker;
    private ExecutorService worker;
    @Getter
    private volatile boolean running;

    public RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                        RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                        String pluginVersion, String proxyVersion,
                        Function<VeloChatXSystemMessage, String> messageRenderer) {
        this(credentials, transport, outbox, rpc, logger, pluginVersion, proxyVersion,
                messageRenderer, null, null);
    }

    /**
     * Constructor for tests: inject executors and drive the lifecycle methods directly.
     */
    RemoteClient(RemoteCredentialService credentials, RemoteTransport transport,
                 RemoteResultOutbox outbox, RpcRegistry rpc, LoggerService logger,
                 String pluginVersion, String proxyVersion,
                 Function<VeloChatXSystemMessage, String> messageRenderer,
                 ExecutorService worker, ExecutorService rpcPool) {
        this.credentials = credentials;
        this.transport = transport;
        this.outbox = outbox;
        this.logger = logger;
        // Clamp versions to the server's 64-char limit (ProxyServer#getVersion can be longer).
        this.pluginVersion = RemoteDefaults.clampVersion(pluginVersion);
        this.proxyVersion = RemoteDefaults.clampVersion(proxyVersion);
        this.messageRenderer =
                messageRenderer == null ? template -> template.getKey() : messageRenderer;
        this.worker = worker;
        this.failureHandler = new RemoteFailureHandler(credentials, state, logger, this.messageRenderer,
                this::heartbeatOnce, this::requestReconnect);
        this.commandProcessor = new RemoteCommandProcessor(
                transport, outbox, rpc, state, logger, failureHandler, rpcPool);
        this.sseWorker = new RemoteSseWorker(credentials, transport, state, logger,
                this::handleCommand, failureHandler, () -> running);
    }

    private void requestReconnect() {
        sseWorker.requestReconnect();
    }

    /**
     * Create the background worker executor. Idempotent; injected test executors are kept.
     */
    public void init() {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "velochatx-remote-worker");
                thread.setDaemon(true);
                return thread;
            });
        }
        commandProcessor.init();
    }

    /**
     * Test hook: drive the lifecycle methods directly without background threads.
     */
    void forceRunning(boolean value) {
        running = value;
    }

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
                failureHandler.reset();
                requestReconnect();
                logger.info("Remote monitoring reconnecting as " + credentials.maskedKey()
                        + " / instance " + credentials.instanceId().orElse("<none>"));
            }
            return;
        }
        if (!credentials.enabled()) return;
        if (!credentials.hasKey()) {
            logger.info(messageRenderer.apply(VeloChatXSystemMessage.REMOTE_KEY_HINT));
            return;
        }
        init();
        state.resume();
        failureHandler.reset();
        running = true;
        worker.execute(this::workLoop);
        sseWorker.start();
        logger.info("Remote monitoring connecting as " + credentials.maskedKey()
                + " / instance " + credentials.instanceId().orElse("<none>"));
        logger.debug("Remote client started: endpoint={0}, key={1}, instance={2}, heartbeatInterval={3}ms",
                credentials.endpoint(), credentials.maskedKey(), credentials.instanceId().orElse("<none>"),
                RemoteDefaults.HEARTBEAT_INTERVAL_MS);
    }

    /**
     * Stop outbound traffic without shutting the executors down; {@link #start()} can resume.
     */
    public void pause() {
        if (!running) {
            return;
        }
        running = false;
        sseWorker.pause();
        credentials.markStatus(RemoteConnectionStatus.DISCONNECTED);
        failureHandler.clearTransportDegraded();
        logger.info("Remote monitoring disconnected.");
    }

    /**
     * Final shutdown: stop loops, flush the outbox, then release executors and transport.
     */
    public void stop() {
        pause();
        flushOutbox();
        if (worker != null) {
            worker.shutdownNow();
        }
        commandProcessor.close();
        transport.close();
    }

    private void workLoop() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                heartbeatOnce();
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

    /**
     * One bounded heartbeat. The worker loop calls it on each tick; tests call it directly.
     * Synchronized so a conflict-triggered immediate heartbeat cannot race the worker tick.
     */
    public synchronized void heartbeatOnce() {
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
            String displayName = transport.heartbeat(request);
            credentials.updateDisplayName(displayName);
            credentials.markStatus(RemoteConnectionStatus.CONNECTED);
            failureHandler.clearTransportDegraded();
            state.clearNotFound();
            state.heartbeatSent(System.currentTimeMillis(), RemoteDefaults.HEARTBEAT_INTERVAL_MS);
            logger.debug("Remote heartbeat #{0} ok: displayName={1}", seq, displayName);
        } catch (RemoteApiException e) {
            logger.debug("Remote heartbeat #{0} rejected: {1}", seq, e.describe());
            handleError(e, false);
            // Push the schedule out on every rejection so unknown errors do not retry every tick.
            if (!e.is(RemoteCodes.RATE_LIMITED)) {
                state.heartbeatSent(System.currentTimeMillis(), RemoteDefaults.HEARTBEAT_INTERVAL_MS);
            }
        } catch (IOException e) {
            logger.debug("Remote heartbeat #{0} network error: {1}", seq, e.toString());
            failureHandler.transportFailure("heartbeat: " + e.getMessage());
            state.heartbeatSent(System.currentTimeMillis(), RemoteDefaults.HEARTBEAT_INTERVAL_MS);
        }
    }

    /**
     * Execute an explicit RPC command idempotently, persist the result, then upload it.
     */
    public void handleCommand(RemoteDto.CommandFrame frame) {
        commandProcessor.handleCommand(frame);
    }

    /**
     * Upload acknowledged outbox rows; failures stay queued for the next tick.
     */
    public void flushOutbox() {
        commandProcessor.flushOutbox();
    }

    void handleError(RemoteApiException error, boolean sse) {
        failureHandler.handle(error, sse);
    }

    public RemoteStatusInfo statusInfo() {
        return new RemoteStatusInfo(
                credentials.enabled(),
                running && !state.isHalted() && credentials.status() == RemoteConnectionStatus.CONNECTED,
                credentials.maskedKey(),
                credentials.instanceId().orElse("<none>"),
                credentials.displayName(),
                credentials.status().name(),
                state.lastEventId(),
                state.haltReason(),
                outbox.count());
    }

    public record RemoteStatusInfo(boolean configured, boolean connected, String key, String instanceId,
                                   String displayName, String connectionState, String lastEventId,
                                   String haltReason, int queuedResults) {
    }
}
