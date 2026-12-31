package cn.nitrowater.velochatx.domain.remote.transport;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteCodes;
import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.velochatx.domain.remote.protocol.RemotePaths;
import cn.nitrowater.waterapi.utils.JsonUtil;
import cn.nitrowater.waterapi.web.SseConnection;
import cn.nitrowater.waterapi.web.WebHttpClient;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * {@link RemoteTransport} adapter over the shared waterapi HTTP/SSE client. It keeps the
 * NitroWater instance protocol here: bearer auth, API paths, {@code ApiResponse} envelope unwrap
 * and protocol error mapping. Session cookies/CSRF/device fingerprints are intentionally absent.
 */
public final class HttpRemoteTransport implements RemoteTransport {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private final Supplier<String> endpointSupplier;
    private final Supplier<String> keySupplier;
    private final WebHttpClient http;

    public HttpRemoteTransport(Supplier<String> endpointSupplier, Supplier<String> keySupplier, boolean tlsVerify) {
        this.endpointSupplier = endpointSupplier;
        this.keySupplier = keySupplier;
        this.http = new WebHttpClient(CONNECT_TIMEOUT, REQUEST_TIMEOUT, tlsVerify);
    }

    private String base() throws IOException {
        String endpoint = endpointSupplier.get();
        String base = RemotePaths.apiBase(endpoint == null ? "" : endpoint);
        if (base.isEmpty()) {
            throw new IOException("remote.endpoint is not configured");
        }
        return base;
    }

    private Map<String, String> authHeaders() throws IOException {
        String key = keySupplier.get();
        if (key == null || key.isEmpty()) {
            throw new IOException("No remote api key configured");
        }
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + key);
        return headers;
    }

    private JsonObject post(String path, Object body) throws IOException, RemoteApiException {
        WebHttpClient.Response response = http.postJson(base() + path, body, authHeaders());
        int status = response.status();
        JsonObject envelope = JsonUtil.parseObjectOrNull(response.body());
        if (status < 200 || status >= 300) {
            throw failure(status, envelope);
        }
        if (envelope == null) {
            throw new RemoteApiException(status, RemoteCodes.BAD_PROTOCOL, "Malformed JSON response");
        }
        if (!JsonUtil.bool(envelope, "success", true)) {
            throw failure(status, envelope);
        }
        var data = envelope.get("data");
        return data == null || !data.isJsonObject() ? JsonUtil.object() : data.getAsJsonObject();
    }

    private static RemoteApiException failure(int status, JsonObject envelope) {
        String fallback = "HTTP " + status;
        String code = JsonUtil.string(envelope, "code", "");
        if (code.isBlank()) {
            code = switch (status) {
                case 400 -> RemoteCodes.BAD_PROTOCOL;
                case 401 -> RemoteCodes.UNAUTHORIZED;
                case 403 -> RemoteCodes.FORBIDDEN;
                case 404 -> RemoteCodes.NOT_FOUND;
                case 409 -> RemoteCodes.CONFLICT;
                case 429 -> RemoteCodes.RATE_LIMITED;
                case 503 -> RemoteCodes.OFFLINE;
                default -> "http_" + status;
            };
        }
        String message = JsonUtil.string(envelope, "message", fallback);
        if (message.isBlank()) {
            message = fallback;
        }
        return new RemoteApiException(status, code, message.length() > 256 ? message.substring(0, 256) : message);
    }

    @Override
    public String heartbeat(RemoteDto.HeartbeatReq request) throws IOException, RemoteApiException {
        return JsonUtil.string(post(RemotePaths.HEARTBEAT, request), "displayName", "");
    }

    @Override
    public SseConnection openSse(String instanceId, String lastEventId)
            throws IOException, RemoteApiException {
        String query = "?instanceId=" + URLEncoder.encode(instanceId, StandardCharsets.UTF_8);
        Map<String, String> headers = authHeaders();
        headers.put("Accept", "text/event-stream");
        if (lastEventId != null && !lastEventId.isEmpty()) {
            headers.put("Last-Event-ID", lastEventId);
        }
        WebHttpClient.StreamResponse response = http.openStream(
                base() + RemotePaths.COMMAND_STREAM + query, headers);
        if (response.status() < 200 || response.status() >= 300) {
            throw failure(response.status(), JsonUtil.parseObjectOrNull(response.readBody()));
        }
        return new SseConnection(
                new BufferedReader(new InputStreamReader(response.stream(), StandardCharsets.UTF_8)));
    }

    @Override
    public void uploadResult(String commandId, RemoteDto.CommandResultReq result)
            throws IOException, RemoteApiException {
        post(RemotePaths.resultPath(commandId), result);
    }

    @Override
    public void close() {
        http.close();
    }
}
