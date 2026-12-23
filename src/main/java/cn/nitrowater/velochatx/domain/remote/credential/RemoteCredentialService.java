package cn.nitrowater.velochatx.domain.remote.credential;

/**
 * Contract for the remote API key and plugin-generated instance UUID.
 * <p>
 * Identity is {@code (key_id, instanceId)}. Rotating the key with {@code vcx remote set} keeps
 * both the UUID and the cached display name; only a real 409 clone conflict rotates the UUID.
 * The {@code VCX_REMOTE_API_KEY} environment variable wins over the stored key and is never
 * written to disk.
 * </p>
 */
public interface RemoteCredentialService {

    String ENV_KEY = "VCX_REMOTE_API_KEY";

    static boolean isValidKey(String key) {
        if (key == null || !key.startsWith("nw_") || key.length() != 3 + 43) {
            return false;
        }
        for (int i = 3; i < key.length(); i++) {
            char c = key.charAt(i);
            boolean allowed = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    static String mask(String key) {
        if (key == null) {
            return "<none>";
        }
        return "nw_****" + key.substring(Math.max(0, key.length() - 4));
    }

    boolean enabled();

    String endpoint();

    /**
     * Always on, except for a debug-only system property / environment override.
     */
    boolean tlsVerify();

    /**
     * @return the active key (environment first), or {@code null} when none is configured
     */
    String apiKey();

    boolean hasKey();

    /**
     * @return a log-safe form, e.g. {@code nw_****ab12}
     */
    String maskedKey();

    java.util.Optional<String> instanceId();

    String displayName();

    RemoteConnectionStatus status();

    void markStatus(RemoteConnectionStatus status);

    /**
     * Cache the display name echoed by N on heartbeat so page renames stay in sync.
     */
    void updateDisplayName(String name);

    /**
     * Install or rotate the API key. The instance UUID and display name are deliberately kept.
     *
     * @throws IllegalArgumentException when the key does not match {@code nw_<43 base64url>}
     */
    void setKey(String rawKey);

    /**
     * Rotate the instance UUID after a clone conflict (409). Never touches key or display name.
     *
     * @return {@code false} when H2 refused the write, in which case the old UUID stays in use
     */
    boolean rotateInstanceId();
}
