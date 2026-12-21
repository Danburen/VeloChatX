package cn.nitrowater.velochatx.domain.remote.transport;

import cn.nitrowater.velochatx.domain.remote.RemoteApiException;
import com.google.gson.JsonObject;

import java.io.IOException;

/**
 * Outbound boundary for every N instance-API call (no cookies, CSRF or device headers).
 */
public interface RemoteTransport {

    /**
     * POST a JSON body and unwrap the {@code ApiResponse} envelope.
     *
     * @return the {@code data} object
     * @throws RemoteApiException when N rejects the request (branch on {@code code()})
     */
    JsonObject post(String path, Object body) throws IOException, RemoteApiException;

    /**
     * Open the command SSE stream; the caller owns and closes the returned reader.
     */
    SseConnection openSse(String instanceId, String lastEventId) throws IOException, RemoteApiException;
}
