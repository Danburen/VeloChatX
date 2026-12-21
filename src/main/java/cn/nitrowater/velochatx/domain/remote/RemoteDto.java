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

    public record StatusReq(int v, String instanceId, long seq, long timestamp, JsonObject data) {
    }

    /**
     * Bare SSE {@code command} frame (not wrapped in ApiResponse).
     */
    public record CommandFrame(long eventId, String commandId, String method, JsonObject params,
                               long issuedAt) {
    }

    public record CommandResultReq(String commandId, String result, JsonObject data, String error) {
    }
}
