package cn.nitrowater.velochatx.domain.remote.rpc;

import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;

/**
 * Result of one explicit RPC call. {@link #status()} maps to the wire {@code status},
 * {@link #error()} to the wire {@code message}, and {@link #data()} to the wire {@code data}.
 */
public record RpcResult(String status, JsonObject data, String error) {

    private static final int MAX_ERROR_BYTES = 512;

    public static RpcResult ok(JsonObject data) {
        return new RpcResult("OK", data == null ? RemoteJson.object() : data, null);
    }

    public static RpcResult error(String message) {
        return new RpcResult("ERROR", RemoteJson.object(), trim(message));
    }

    public static RpcResult timeout() {
        return new RpcResult("TIMEOUT", RemoteJson.object(), "execution timed out");
    }

    private static String trim(String message) {
        String value = message == null ? "execution failed" : message;
        if (value.getBytes(StandardCharsets.UTF_8).length <= MAX_ERROR_BYTES) {
            return value;
        }
        // Trim by code point so a multi-byte character is never cut in half.
        StringBuilder out = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            int width = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (bytes + width > MAX_ERROR_BYTES) {
                break;
            }
            out.appendCodePoint(cp);
            bytes += width;
            i += Character.charCount(cp);
        }
        return out.toString();
    }
}
