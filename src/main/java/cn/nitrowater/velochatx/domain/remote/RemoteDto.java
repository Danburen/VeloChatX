package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;

/**
 * Wire DTOs shared by the transport and the client. Field names mirror N's DTO records.
 */
public final class RemoteDto {

    private RemoteDto() {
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
