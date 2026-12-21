package cn.nitrowater.velochatx.domain.remote;

/**
 * Protocol constants for N's instance API; not user-configurable.
 */
public final class RemoteDefaults {

    public static final int PROTOCOL_VERSION = 1;
    public static final long HEARTBEAT_INTERVAL_MS = 30_000L;
    public static final long REPORT_INTERVAL_MS = 5_000L;
    public static final int PAYLOAD_LIMIT_BYTES = 2_048;
    public static final int QUEUE_LIMIT = 200;
    public static final long RPC_TIMEOUT_SECONDS = 10L;
    /**
     * Default and maximum page size accepted by the audit-log query RPC.
     */
    public static final int AUDIT_PAGE_SIZE_DEFAULT = 20;
    public static final int AUDIT_PAGE_SIZE_MAX = 50;
    /**
     * UTF-8 budget for the paginated audit response data (leaves room in the 8192-char outbox).
     */
    public static final int AUDIT_RESPONSE_LIMIT_BYTES = 6_144;
    public static final boolean TLS_VERIFY = true;

    /**
     * Debug-only opt-out (requires {@code debug: true} in config.yml).
     */
    public static final String TLS_VERIFY_PROPERTY = "velochatx.remote.tls.verify";
    public static final String TLS_VERIFY_ENV = "VCX_REMOTE_TLS_VERIFY";

    private RemoteDefaults() {
    }
}
