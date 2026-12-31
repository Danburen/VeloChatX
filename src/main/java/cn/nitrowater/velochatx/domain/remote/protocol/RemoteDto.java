package cn.nitrowater.velochatx.domain.remote.protocol;

import cn.nitrowater.waterapi.utils.JsonUtil;
import com.google.gson.JsonObject;

/**
 * Wire DTOs shared by the transport and the client. Field names mirror N's DTO records.
 */
public final class RemoteDto {

    private RemoteDto() {
    }

    /**
     * Parses one bare-JSON command payload from an SSE frame.
     */
    public static CommandFrame parseCommandFrame(String json) {
        JsonObject object = JsonUtil.parseObject(json);
        JsonObject params = null;
        var paramsElement = object.get("params");
        if (paramsElement != null && paramsElement.isJsonObject()) {
            params = paramsElement.getAsJsonObject();
        }
        return new CommandFrame(
                JsonUtil.number(object, "eventId", 0L),
                JsonUtil.string(object, "commandId", ""),
                JsonUtil.string(object, "method", ""),
                params,
                JsonUtil.number(object, "issuedAt", 0L));
    }

    public record HeartbeatReq(int v, String instanceId, String bootId, long seq, long startTime,
                               String pluginVersion, String proxyVersion) {
    }

    /**
     * Bare SSE {@code command} frame (not wrapped in ApiResponse).
     */
    public record CommandFrame(long eventId, String commandId, String method, JsonObject params,
                               long issuedAt) {
    }

    /**
     * Body for {@code POST /commands/{commandId}/result}; the command id travels in the path.
     */
    public record CommandResultReq(String status, String message, JsonObject data) {
    }
}
