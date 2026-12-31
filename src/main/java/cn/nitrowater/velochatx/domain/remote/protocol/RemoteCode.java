package cn.nitrowater.velochatx.domain.remote.protocol;

/**
 * Machine-readable error codes returned by N's instance API.
 */
public enum RemoteCode {
    BAD_PROTOCOL("instance_bad_protocol"),
    UNAUTHORIZED("instance_unauthorized"),
    FORBIDDEN("instance_forbidden"),
    LIMIT_EXCEEDED("instance_limit_exceeded"),
    CONFLICT("instance_conflict"),
    RATE_LIMITED("instance_rate_limited"),
    OFFLINE("instance_offline"),
    /**
     * NitroWater switched the whole instance integration off (503).
     */
    DISABLED("instance_integration_disabled"),
    NOT_FOUND("not_found"),
    /**
     * A wire code this client does not know yet (newer server, proxy error); the raw code is
     * preserved on {@link RemoteApiException} for diagnostics.
     */
    UNKNOWN("");

    private final String wireCode;

    RemoteCode(String wireCode) {
        this.wireCode = wireCode;
    }

    public String wireCode() {
        return wireCode;
    }

    public static RemoteCode fromWire(String wireCode) {
        if (wireCode != null && !wireCode.isEmpty()) {
            for (RemoteCode code : values()) {
                if (code != UNKNOWN && code.wireCode.equals(wireCode)) {
                    return code;
                }
            }
        }
        return UNKNOWN;
    }

    /**
     * Fallback used when an error response omits {@code code}; http_5xx (or any 5xx status) stays
     * transient at the handler, which also receives the HTTP status.
     */
    public static RemoteCode fromStatus(int status) {
        return switch (status) {
            case 400 -> BAD_PROTOCOL;
            case 401 -> UNAUTHORIZED;
            case 403 -> FORBIDDEN;
            case 404 -> NOT_FOUND;
            case 409 -> CONFLICT;
            case 429 -> RATE_LIMITED;
            case 503 -> OFFLINE;
            default -> UNKNOWN;
        };
    }
}
