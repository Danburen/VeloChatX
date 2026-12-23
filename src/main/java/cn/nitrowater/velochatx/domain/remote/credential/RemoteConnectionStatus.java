package cn.nitrowater.velochatx.domain.remote.credential;

/**
 * Persisted remote connection state, stored as a stable {@code TINYINT} code in
 * {@code remote_credential.status}.
 */
public enum RemoteConnectionStatus {
    IDLE(0),
    CONNECTED(1),
    DISCONNECTED(2),
    RECONNECTING(3),
    REVOKED(4);

    private final int code;

    RemoteConnectionStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /**
     * Resolve a persisted numeric code.
     *
     * @throws IllegalArgumentException when the code is unknown
     */
    public static RemoteConnectionStatus fromCode(int code) {
        for (RemoteConnectionStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown remote connection status code: " + code);
    }
}
