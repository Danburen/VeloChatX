package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDefaults;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.velochatx.domain.remote.queue.RemoteResultOutbox;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcResult;
import cn.nitrowater.velochatx.domain.remote.transport.RemoteTransport;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.utils.JsonUtil;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Executes explicit RPC commands on a bounded timeout and uploads durable results from the outbox.
 */
final class RemoteCommandProcessor {

    private final RemoteTransport transport;
    private final RemoteResultOutbox outbox;
    private final RpcRegistry rpc;
    private final RemoteStateMachine state;
    private final LoggerService logger;
    private final RemoteFailureHandler failureHandler;
    private ExecutorService rpcPool;

    RemoteCommandProcessor(RemoteTransport transport, RemoteResultOutbox outbox, RpcRegistry rpc,
                           RemoteStateMachine state, LoggerService logger,
                           RemoteFailureHandler failureHandler, ExecutorService rpcPool) {
        this.transport = transport;
        this.outbox = outbox;
        this.rpc = rpc;
        this.state = state;
        this.logger = logger;
        this.failureHandler = failureHandler;
        this.rpcPool = rpcPool;
    }

    void init() {
        if (rpcPool == null) {
            rpcPool = Executors.newCachedThreadPool(runnable -> {
                Thread thread = new Thread(runnable, "velochatx-remote-rpc");
                thread.setDaemon(true);
                return thread;
            });
        }
    }

    void handleCommand(RemoteDto.CommandFrame frame) {
        if (frame == null || frame.commandId().isEmpty()) {
            return;
        }
        if (!state.rememberCommand(frame.commandId())) {
            return; // replay after reconnect: already executed
        }
        JsonObject params = frame.params() == null ? JsonUtil.object() : frame.params();
        logger.debug("Remote command received: id={0}, event={1}, method={2}, params={3}, issuedAt={4}",
                frame.commandId(), frame.eventId(), frame.method(), JsonUtil.write(params), frame.issuedAt());
        RpcResult rpcResult;
        Future<RpcResult> future = rpcPool.submit(() -> rpc.dispatch(frame.method(), params));
        try {
            rpcResult = future.get(RemoteDefaults.RPC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            rpcResult = RpcResult.timeout();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            rpcResult = RpcResult.error("interrupted");
        } catch (Exception e) {
            future.cancel(true);
            rpcResult = RpcResult.error(e.getMessage());
        }
        JsonObject data = rpcResult.data() == null ? JsonUtil.object() : rpcResult.data();
        logger.debug("Remote command {0} finished: method={1}, status={2}, message={3}, data={4}",
                frame.commandId(), frame.method(), rpcResult.status(), rpcResult.message(),
                JsonUtil.write(data));
        RemoteDto.CommandResultReq payload =
                new RemoteDto.CommandResultReq(rpcResult.status(), rpcResult.message(), data);
        try {
            outbox.enqueue(frame.commandId(), payload);
            outbox.trim(RemoteDefaults.QUEUE_LIMIT);
        } catch (RuntimeException e) {
            logger.warning("Failed to persist remote command result: " + e.getMessage(), e);
            return;
        }
        flushOutbox();
    }

    /**
     * Upload acknowledged outbox rows; failures stay queued for the next tick.
     */
    void flushOutbox() {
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
                logger.debug("Remote result uploading: id={0}, command={1}, status={2}, message={3}",
                        item.id(), item.commandId(), item.result().status(), item.result().message());
                transport.uploadResult(item.commandId(), item.result());
                outbox.delete(item.id());
                logger.debug("Remote result acknowledged: command={0}", item.commandId());
            } catch (RemoteApiException e) {
                failureHandler.handle(e, false);
                return;
            } catch (IOException e) {
                failureHandler.transportFailure("result upload: " + e.getMessage());
                return;
            } catch (RuntimeException e) {
                logger.warning("Failed to update remote result outbox: " + e.getMessage());
                return;
            }
        }
    }

    void close() {
        if (rpcPool != null) {
            rpcPool.shutdownNow();
        }
    }
}
