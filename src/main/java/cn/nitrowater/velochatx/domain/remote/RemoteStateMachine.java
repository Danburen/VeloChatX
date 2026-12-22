package cn.nitrowater.velochatx.domain.remote;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory runtime state for the remote platform entry. Pure enough to test without sockets:
 * the client feeds it and asks it whether the next heartbeat is due.
 */
public final class RemoteStateMachine {

    private static final long MIN_HEARTBEAT_INTERVAL_MS = 5_000L;
    private static final int MAX_SEEN_COMMANDS = 1_024;
    private static final int MAX_CONFLICTS = 3;
    private final Set<String> seenCommands = ConcurrentHashMap.newKeySet();
    private volatile long heartbeatSeq;
    private volatile String lastEventId = "";
    private volatile long nextHeartbeatAt;
    private volatile int consecutiveConflicts;
    private volatile int conflictRetries;
    private volatile int consecutiveNotFound;
    private volatile boolean halted;
    private volatile String haltReason = "";

    public long nextHeartbeatSeq() {
        return heartbeatSeq;
    }

    public String lastEventId() {
        return lastEventId;
    }

    public void setLastEventId(String id) {
        if (id != null && !id.isEmpty()) {
            lastEventId = id;
        }
    }

    public boolean isHalted() {
        return halted;
    }

    public String haltReason() {
        return haltReason;
    }

    /**
     * Fatal rejections (401/403/limit/disabled) stop every outbound call until an explicit reconnect.
     */
    public void halt(String reason) {
        halted = true;
        haltReason = reason == null ? "" : reason;
    }

    public void resume() {
        halted = false;
        haltReason = "";
        consecutiveConflicts = 0;
        conflictRetries = 0;
        consecutiveNotFound = 0;
        nextHeartbeatAt = 0L;
    }

    /**
     * Make the next heartbeat immediately due (e.g. after rotating the instance UUID or a
     * server-side {@code not_found} rejection).
     */
    public void requestHeartbeatNow() {
        nextHeartbeatAt = 0L;
    }

    /**
     * Test hook: make the next heartbeat immediately due.
     */
    void forceDue() {
        requestHeartbeatNow();
    }

    public boolean heartbeatDue(long now) {
        return !halted && now >= nextHeartbeatAt;
    }

    public void heartbeatSent(long now, long configuredIntervalMs) {
        heartbeatSeq++;
        nextHeartbeatAt = now + Math.max(MIN_HEARTBEAT_INTERVAL_MS, configuredIntervalMs);
    }

    /**
     * Backoff after a 429.
     */
    public void rateLimited() {
        nextHeartbeatAt = System.currentTimeMillis() + MIN_HEARTBEAT_INTERVAL_MS * 2;
    }

    /**
     * @return {@code true} when this command id has not been executed before
     */
    public boolean rememberCommand(String commandId) {
        if (commandId == null || commandId.isEmpty()) {
            return false;
        }
        if (seenCommands.size() > MAX_SEEN_COMMANDS) {
            seenCommands.clear();
        }
        return seenCommands.add(commandId);
    }

    /**
     * Count one SSE 409 while waiting for a just-closed stream to be cleaned up on the server.
     *
     * @return the number of consecutive SSE conflict retries since the last rotation / connect
     */
    public int noteConflictRetry() {
        return ++conflictRetries;
    }

    public void resetConflictRetries() {
        conflictRetries = 0;
    }

    /**
     * @return the number of consecutive 409s that already rotated the UUID, used to stop infinite
     * clone-correction loops
     */
    public int noteConflict() {
        return ++consecutiveConflicts;
    }

    public void clearConflict() {
        consecutiveConflicts = 0;
        conflictRetries = 0;
    }

    public boolean conflictLimitReached() {
        return consecutiveConflicts >= MAX_CONFLICTS;
    }

    public int noteNotFound() {
        return ++consecutiveNotFound;
    }

    public void clearNotFound() {
        consecutiveNotFound = 0;
    }

    public boolean notFoundLimitReached() {
        return consecutiveNotFound >= MAX_CONFLICTS;
    }
}
