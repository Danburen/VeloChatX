package cn.nitrowater.velochatx.domain.remote.doc;

import java.util.List;

/**
 * VeloChatX remote RPC API.
 * <p>
 * This interface documents the JSON objects exchanged with the owner-facing dashboard. It is
 * never executed. The dispatcher is RemoteRpcServiceImpl; the authoritative capability list is
 * RemoteCapability. Every command carries a "method" name and a "params" object; its "data"
 * object uses the response fields documented below.
 * <p>
 * Only the explicit methods listed here exist. There is no reflection or generic invoke entry
 * point, and there is no local permission tier.
 *
 * @javadoc
 */
public interface RemoteRpcApiDoc {

    /**
     * Get the current instance status snapshot.
     *
     * @return instance status
     * @apiNote Requires confirmation: false. Returns runtime counters, protocol and plugin
     * versions, the explicit capability list and, when audit rows exist, the latest audit entry
     * plus up to 5 recent audit entries. The "state" field is RUNNING for the status RPC.
     * Optional audit fields are omitted while the audit log is empty. The periodic status
     * report shares these summary fields and is sent only while a dashboard viewer is
     * connected.
     */
    StatusResult status();

    /**
     * List online players.
     *
     * @return online player summary
     * @apiNote Requires confirmation: false. Returns the total online player count and at most
     * 40 player names. The "names" field is the legacy string form; prefer "playerNames".
     */
    OnlinePlayersResult onlinePlayers();

    /**
     * Query the persisted remote-command audit log.
     *
     * @param request paging parameters
     * @return one page of audit entries
     * @apiNote Requires confirmation: false. Rows are ordered newest first and the database
     * keeps at most 200 entries. A "page" below 1 is normalized to 1. "pageSize" defaults to
     * 20, values below 1 fall back to the default, and values above 50 are capped at 50.
     * Response data is trimmed from the tail when its UTF-8 JSON exceeds 6144 bytes; check
     * "truncated" and "returned" before requesting more entries.
     */
    AuditLogPage queryAuditLog(AuditLogQuery request);

    /**
     * Broadcast a chat message to all proxies and servers.
     *
     * @param request broadcast payload
     * @return broadcast acknowledgement
     * @apiNote Requires confirmation: false. Runs on the proxy main thread within the 10 second
     * RPC timeout.
     */
    BroadcastResult broadcast(BroadcastRequest request);

    /**
     * Reload plugin configuration.
     *
     * @return reload acknowledgement
     * @apiNote Requires confirmation: true. The owner must explicitly confirm this system
     * operation before sending it. Runs on the proxy main thread within the 10 second RPC
     * timeout.
     */
    ReloadResult reload();

    /**
     * Instance status response.
     */
    class StatusResult {
        /**
         * Current online player count.
         */
        public int onlinePlayers;
        /**
         * Declared servers known to Velocity (not process liveness).
         */
        public int servers;
        /**
         * Declared servers missing from Velocity's server registry.
         */
        public int offlineServers;
        /**
         * Declared servers from configuration.
         */
        public int declaredServers;
        /**
         * Servers registered in Velocity.
         */
        public int registeredServers;
        /**
         * Velocity-registered servers not declared in configuration.
         */
        public int unboundServers;
        /**
         * Number of loaded channels.
         */
        public int channels;
        /**
         * Total configured broadcast messages (global plus locale).
         */
        public int broadcasts;
        /**
         * Number of server binding issues.
         */
        public int bindingIssues;
        /**
         * Number of warning-level binding issues.
         */
        public long bindingWarnings;
        /**
         * Remote protocol version.
         */
        public int protocolVersion;
        /**
         * Plugin version.
         */
        public String pluginVersion;
        /**
         * Explicit RPC capabilities; each entry has "method" and "requiresConfirmation".
         */
        public List<RpcCapabilityInfo> capabilities;
        /**
         * RUNNING for the status RPC.
         */
        public String state;
        /**
         * Latest audit entry; omitted when no audit rows exist.
         */
        public AuditEntry lastCommandResult;
        /**
         * Up to 5 most recent audit entries; omitted when no audit rows exist.
         */
        public List<AuditEntry> recentCommandResults;
    }

    /**
     * One entry in the advertised RPC capability list.
     */
    class RpcCapabilityInfo {
        /**
         * RPC method name.
         */
        public String method;
        /**
         * Whether the owner must confirm this operation before it is sent.
         */
        public boolean requiresConfirmation;
    }

    /**
     * Online players response.
     */
    class OnlinePlayersResult {
        /**
         * Total online player count.
         */
        public int count;
        /**
         * Legacy string representation of the player name list.
         */
        public String names;
        /**
         * At most 40 online player names.
         */
        public List<String> playerNames;
    }

    /**
     * Audit log paging parameters.
     */
    class AuditLogQuery {
        /**
         * Page number, 1-based; defaults to 1 and values below 1 are normalized to 1.
         */
        public int page;
        /**
         * Rows per page; defaults to 20 and is capped at 50.
         */
        public int pageSize;
    }

    /**
     * One page of audit entries.
     */
    class AuditLogPage {
        /**
         * Effective page number.
         */
        public int page;
        /**
         * Effective page size.
         */
        public int pageSize;
        /**
         * Total number of stored audit rows.
         */
        public long total;
        /**
         * Total number of pages for the effective page size.
         */
        public int totalPages;
        /**
         * Number of entries actually returned after trimming.
         */
        public int returned;
        /**
         * Present and true only when entries were trimmed to fit the byte budget.
         */
        public Boolean truncated;
        /**
         * Audit entries, newest first.
         */
        public List<AuditEntry> items;
    }

    /**
     * One persisted remote-command audit entry.
     */
    class AuditEntry {
        /**
         * Command identifier assigned by the dashboard.
         */
        public String id;
        /**
         * RPC method name.
         */
        public String method;
        /**
         * Execution result, for example OK or ERROR.
         */
        public String result;
        /**
         * Error message; omitted when empty.
         */
        public String error;
        /**
         * Completion time as Unix epoch milliseconds.
         */
        public long finishedAt;
    }

    /**
     * Broadcast request.
     */
    class BroadcastRequest {
        /**
         * Chat message to broadcast; defaults to an empty string when absent.
         */
        public String message;
    }

    /**
     * Broadcast acknowledgement.
     */
    class BroadcastResult {
        /**
         * Always true on success.
         */
        public boolean sent;
    }

    /**
     * Configuration reload acknowledgement.
     */
    class ReloadResult {
        /**
         * Always true on success.
         */
        public boolean reloaded;
    }
}
