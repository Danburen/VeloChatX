package cn.nitrowater.velochatx.domain.remote.transport;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.waterapi.web.SseConnection;

import java.io.IOException;

/**
 * Outbound boundary for every N instance-API call (no cookies, CSRF or device headers).
 */
public interface RemoteTransport extends AutoCloseable {

    /**
     * Register or refresh this instance and return the display name echoed by N.
     *
     * @throws RemoteApiException when N rejects the request (branch on {@code code()})
     */
    String heartbeat(RemoteDto.HeartbeatReq request) throws IOException, RemoteApiException;

    /**
     * Open the command SSE stream; the caller owns and closes the returned reader.
     */
    SseConnection openSse(String instanceId, String lastEventId) throws IOException, RemoteApiException;

    /**
     * Upload one command result; the command id travels in the path.
     */
    void uploadResult(String commandId, RemoteDto.CommandResultReq result)
            throws IOException, RemoteApiException;

    @Override
    default void close() {
    }
}
