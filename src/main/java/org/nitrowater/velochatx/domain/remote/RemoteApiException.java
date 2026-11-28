package org.nitrowater.velochatx.domain.remote;

/** A rejection from N, carrying the {@code code} from the {@code ApiResponse} envelope. */
public class RemoteApiException extends Exception {

    private final int status;
    private final String code;

    public RemoteApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public RemoteApiException(int status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public boolean is(String expected) {
        return expected.equals(code);
    }

    /** @return a log-safe description (never includes request bodies or keys) */
    public String describe() {
        return "HTTP " + status + " / " + code + ": " + getMessage();
    }
}
