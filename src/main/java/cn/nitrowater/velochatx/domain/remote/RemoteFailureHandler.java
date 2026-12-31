package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.credential.RemoteConnectionStatus;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteCodes;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.logger.LoggerService;

import java.util.function.Function;

/**
 * Applies protocol error policy: fatal halts, clone-conflict rotation, rate limits and one-shot
 * outage warnings. Heartbeat and reconnect actions are delegated back to the client/worker.
 */
final class RemoteFailureHandler {

    /**
     * A just-disconnected command stream can stay alive on NitroWater for a few keep-alive
     * intervals (normal restart / reload), so retry the same instanceId before treating a 409 as
     * a real clone and rotating the UUID. Seven conflicts span the full SSE backoff (~60s).
     */
    private static final int CONFLICT_RETRIES_BEFORE_ROTATE = 7;

    private final RemoteCredentialService credentials;
    private final RemoteStateMachine state;
    private final LoggerService logger;
    private final Function<VeloChatXSystemMessage, String> messageRenderer;
    private final Runnable heartbeat;
    private final Runnable reconnect;
    /**
     * A site-wide shutdown is reported once per connection attempt, not once per request path.
     */
    private boolean siteDisabledNotified;
    /**
     * A transport outage warns once when it starts instead of on every retry tick.
     */
    private boolean transportDegraded;

    RemoteFailureHandler(RemoteCredentialService credentials, RemoteStateMachine state, LoggerService logger,
                         Function<VeloChatXSystemMessage, String> messageRenderer,
                         Runnable heartbeat, Runnable reconnect) {
        this.credentials = credentials;
        this.state = state;
        this.logger = logger;
        this.messageRenderer = messageRenderer;
        this.heartbeat = heartbeat;
        this.reconnect = reconnect;
    }

    void reset() {
        siteDisabledNotified = false;
        transportDegraded = false;
    }

    void clearTransportDegraded() {
        transportDegraded = false;
    }

    void handle(RemoteApiException error, boolean sse) {
        String code = error.code() == null ? "" : error.code();
        switch (code) {
            case RemoteCodes.UNAUTHORIZED -> {
                state.halt("api key rejected (401)");
                credentials.markStatus(RemoteConnectionStatus.REVOKED);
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
                credentials.markStatus(RemoteConnectionStatus.DISCONNECTED);
                if (!siteDisabledNotified) {
                    siteDisabledNotified = true;
                    logger.warning(messageRenderer.apply(VeloChatXSystemMessage.REMOTE_SITE_DISABLED));
                }
            }
            case RemoteCodes.CONFLICT -> {
                if (sse && state.noteConflictRetry() < CONFLICT_RETRIES_BEFORE_ROTATE) {
                    logger.debug("Instance stream conflict (409); retrying with the same instance id: "
                            + error.describe());
                    return;
                }
                if (sse) {
                    state.resetConflictRetries();
                }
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
                    state.requestHeartbeatNow();
                    if (sse) {
                        // Register the new UUID before the next SSE open; otherwise the command
                        // stream hits 404 instance_not_found until the next scheduled heartbeat.
                        heartbeat.run();
                    }
                    reconnect.run();
                } else {
                    logger.warning("Clone detected (409) but H2 refused the UUID update; "
                            + "keeping the old instance id to avoid drift.");
                }
            }
            case RemoteCodes.RATE_LIMITED -> state.rateLimited();
            case RemoteCodes.BAD_PROTOCOL -> logger.warning("Remote protocol rejected: " + error.describe());
            case RemoteCodes.NOT_FOUND -> {
                if (sse) {
                    // The command stream only accepts registered instances; schedule a heartbeat
                    // instead of waiting up to a full 30s interval.
                    state.requestHeartbeatNow();
                }
                state.noteNotFound();
                if (state.notFoundLimitReached()) {
                    logger.warning("Instance is still unknown to NitroWater after 3 attempts: "
                            + error.describe());
                }
            }
            default -> {
                // 5xx/offline failures are recoverable: retry quietly and warn once per outage.
                if (error.status() >= 500 || RemoteCodes.OFFLINE.equals(code) || code.startsWith("http_5")) {
                    transportFailure(error.describe());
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
    void transportFailure(String detail) {
        credentials.markStatus(RemoteConnectionStatus.RECONNECTING);
        if (transportDegraded) {
            logger.debug("Remote still unreachable: {0}", detail);
            return;
        }
        transportDegraded = true;
        logger.warning("Remote connection lost (" + detail + "). Retrying in the background; "
                + "run `vcx remote connect` to retry immediately.");
    }
}
