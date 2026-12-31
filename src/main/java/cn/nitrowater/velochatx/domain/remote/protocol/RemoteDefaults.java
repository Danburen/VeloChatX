package cn.nitrowater.velochatx.domain.remote.protocol;

/**
 * Protocol constants for N's instance API; not user-configurable.
 */
public final class RemoteDefaults {

    public static final int PROTOCOL_VERSION = 1;
    /**
     * Default NitroWater site root used when {@code remote.endpoint} is blank.
     */
    public static final String DEFAULT_ENDPOINT = "https://nitrowater.site";
    public static final long HEARTBEAT_INTERVAL_MS = 30_000L;
    public static final int QUEUE_LIMIT = 200;
    public static final long RPC_TIMEOUT_SECONDS = 10L;
    public static final boolean TLS_VERIFY = true;

    /**
     * Debug-only opt-out (requires {@code debug: true} in config.yml).
     */
    public static final String TLS_VERIFY_PROPERTY = "velochatx.remote.tls.verify";
    public static final String TLS_VERIFY_ENV = "VCX_REMOTE_TLS_VERIFY";

    /**
     * The server validates diagnostic version fields with {@code @Size(max = 64)}.
     */
    private static final int MAX_VERSION_LENGTH = 64;

    private RemoteDefaults() {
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
}
