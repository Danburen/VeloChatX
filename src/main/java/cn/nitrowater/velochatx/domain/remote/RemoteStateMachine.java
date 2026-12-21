package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory runtime state derived from N's heartbeat responses. Pure enough to test without
 * sockets: the client feeds it and asks it whether the next heartbeat/status is due.
 */
public final class RemoteStateMachine {

    private static final long MIN_HEARTBEAT_INTERVAL_MS = 5_000L;
    private static final long MIN_STATUS_INTERVAL_MS = 1_000L;
    private static final int MAX_SEEN_COMMANDS = 1_024;
    private static final int MAX_CONFLICTS = 3;
    private final Set<String> seenCommands = ConcurrentHashMap.newKeySet();
    private volatile int viewers;
    private volatile int reportIntervalMs = 5_000;
    private volatile String instanceState = "IDLE";
    private volatile long heartbeatSeq;
    private volatile long statusSeq;
    private volatile String lastEventId = "";
    private volatile long nextHeartbeatAt;
    private volatile long nextStatusAt;
    private volatile int consecutiveConflicts;
    private volatile int consecutiveNotFound;
    private volatile boolean halted;
    private volatile String haltReason = "";

    /**
     * Merge a heartbeat {@code data} object from N.
     */
    public void acceptHeartbeat(JsonObject data, long fallbackIntervalMs) {
        viewers = Math.max(0, (int) RemoteJson.number(data, "viewers", 0));
        long interval = RemoteJson.number(data, "reportIntervalMs", fallbackIntervalMs);
        reportIntervalMs = (int) (interval > 0 ? Math.min(Integer.MAX_VALUE, interval) : fallbackIntervalMs);
        instanceState = RemoteJson.string(data, "instanceState", "IDLE");
    }

    public int viewers() {
        return viewers;
    }

    public int reportIntervalMs() {
        return reportIntervalMs;
    }

    public String instanceState() {
        return instanceState;
    }

    public long nextHeartbeatSeq() {
        return heartbeatSeq;
    }

    public long nextStatusSeq() {
        return statusSeq;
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
        consecutiveNotFound = 0;
    }

    /**
     * Test hook: make the next heartbeat/status tick immediately due.
     */
    void forceDue() {
        nextHeartbeatAt = 0L;
        nextStatusAt = 0L;
    }

    public boolean heartbeatDue(long now) {
        return !halted && now >= nextHeartbeatAt;
    }

    public void heartbeatSent(long now, long configuredIntervalMs) {
        heartbeatSeq++;
        nextHeartbeatAt = now + Math.max(MIN_HEARTBEAT_INTERVAL_MS, configuredIntervalMs);
    }

    /**
     * Status runs only while a browser is watching, at N's advertised interval.
     */
    public boolean statusDue(long now) {
        return !halted && viewers > 0 && now >= nextStatusAt;
    }

    public void statusSent(long now) {
        statusSeq++;
        nextStatusAt = now + Math.max(MIN_STATUS_INTERVAL_MS, reportIntervalMs);
    }

    /**
     * Backoff after a 429.
     */
    public void rateLimited(boolean status) {
        long now = System.currentTimeMillis();
        if (status) {
            nextStatusAt = now + Math.max(MIN_STATUS_INTERVAL_MS, reportIntervalMs) * 2;
        } else {
            nextHeartbeatAt = now + MIN_HEARTBEAT_INTERVAL_MS * 2;
        }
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
     * @return the number of consecutive 409s, used to stop infinite clone-correction loops
     */
    public int noteConflict() {
        return ++consecutiveConflicts;
    }

    public void clearConflict() {
        consecutiveConflicts = 0;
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
