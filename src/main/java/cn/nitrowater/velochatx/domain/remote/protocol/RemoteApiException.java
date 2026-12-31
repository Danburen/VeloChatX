package cn.nitrowater.velochatx.domain.remote.protocol;

/**
 * A rejection from N, carrying the {@code code} from the {@code ApiResponse} envelope.
 */
public class RemoteApiException extends Exception {

    private final int status;
    private final RemoteCode code;
    /**
     * Original wire code; differs from {@link #code} only when the server sent an unknown code.
     */
    private final String wireCode;

    public RemoteApiException(int status, RemoteCode code, String message) {
        this(status, code, code == RemoteCode.UNKNOWN ? "http_" + status : code.wireCode(), message);
    }

    public RemoteApiException(int status, String wireCode, String message) {
        this(status, RemoteCode.fromWire(wireCode), wireCode, message);
    }

    private RemoteApiException(int status, RemoteCode code, String wireCode, String message) {
        super(message);
        this.status = status;
        this.code = code;
        this.wireCode = wireCode == null ? "" : wireCode;
    }

    public int status() {
        return status;
    }

    public RemoteCode code() {
        return code;
    }

    public String wireCode() {
        return wireCode;
    }

    public boolean is(RemoteCode expected) {
        return code == expected;
    }

    /**
     * @return a log-safe description (never includes request bodies or keys)
     */
    public String describe() {
        return "HTTP " + status + " / " + wireCode + ": " + getMessage();
    }
}
