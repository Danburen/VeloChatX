package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.velochatx.domain.remote.transport.RemoteTransport;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.web.SseConnection;
import cn.nitrowater.waterapi.web.SseReader;

import java.io.IOException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Owns the blocking SSE thread, reconnect backoff and the active stream handle.
 */
final class RemoteSseWorker {

    private static final long LOOP_TICK_MS = 1_000L;
    private static final long MAX_SSE_BACKOFF_MS = 30_000L;

    private final RemoteCredentialService credentials;
    private final RemoteTransport transport;
    private final RemoteStateMachine state;
    private final LoggerService logger;
    private final Consumer<RemoteDto.CommandFrame> commandHandler;
    private final RemoteFailureHandler failureHandler;
    private final BooleanSupplier running;
    private volatile Thread sseThread;
    private volatile SseConnection activeSse;
    private volatile boolean reconnectRequested;

    RemoteSseWorker(RemoteCredentialService credentials, RemoteTransport transport,
                    RemoteStateMachine state, LoggerService logger,
                    Consumer<RemoteDto.CommandFrame> commandHandler,
                    RemoteFailureHandler failureHandler, BooleanSupplier running) {
        this.credentials = credentials;
        this.transport = transport;
        this.state = state;
        this.logger = logger;
        this.commandHandler = commandHandler;
        this.failureHandler = failureHandler;
        this.running = running;
    }

    void start() {
        Thread stream = new Thread(this::loop, "velochatx-remote-sse");
        stream.setDaemon(true);
        sseThread = stream;
        stream.start();
    }

    void pause() {
        Thread stream = sseThread;
        if (stream != null) {
            stream.interrupt();
        }
        closeQuietly(activeSse);
    }

    void requestReconnect() {
        reconnectRequested = true;
        closeQuietly(activeSse);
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

    private void loop() {
        long backoff = 0L;
        while (running.getAsBoolean() && !Thread.currentThread().isInterrupted()) {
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
                state.clearConflict();
                state.clearNotFound();
                logger.debug("Remote SSE connected: instance={0}, lastEventId={1}",
                        instanceId, state.lastEventId());
                SseReader reader = new SseReader(connection.reader(), state.lastEventId());
                reader.readLoop(frame -> {
                    logger.debug("Remote SSE frame: event={0}, lastEventId={1}, data={2}",
                            frame.event(), reader.lastEventId(), frame.data());
                    if (frame.event().isEmpty() || "command".equals(frame.event())) {
                        try {
                            commandHandler.accept(RemoteDto.parseCommandFrame(frame.data()));
                        } catch (RuntimeException e) {
                            logger.warning("Malformed command frame ignored: " + e.getMessage());
                        }
                    }
                    state.setLastEventId(reader.lastEventId());
                    return true;
                });
                state.setLastEventId(reader.lastEventId());
            } catch (RemoteApiException e) {
                failureHandler.handle(e, true);
                backoff = backoff == 0 ? 1_000L : Math.min(MAX_SSE_BACKOFF_MS, backoff * 2);
            } catch (IOException e) {
                failureHandler.transportFailure("command stream: " + e.getMessage());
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
}
