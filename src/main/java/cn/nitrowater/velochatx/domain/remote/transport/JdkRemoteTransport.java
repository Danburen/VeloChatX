package cn.nitrowater.velochatx.domain.remote.transport;

import com.google.gson.JsonObject;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.cert.X509Certificate;
import java.util.function.Supplier;
import cn.nitrowater.velochatx.domain.remote.RemoteApiException;
import cn.nitrowater.velochatx.domain.remote.RemoteCodes;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import cn.nitrowater.velochatx.domain.remote.RemotePaths;

/**
 * {@link RemoteTransport} built on {@link HttpURLConnection} only — no browser EventSource (it
 * cannot set {@code Authorization}). Every request carries exactly the bearer key plus the
 * business JSON; session cookies/CSRF/device fingerprints are intentionally absent.
 */
public final class JdkRemoteTransport implements RemoteTransport {

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    private final String base;
    private final Supplier<String> keySupplier;
    private final SSLSocketFactory socketFactory;

    public JdkRemoteTransport(String endpoint, Supplier<String> keySupplier, boolean tlsVerify) {
        this.base = RemotePaths.apiBase(endpoint);
        this.keySupplier = keySupplier;
        this.socketFactory = tlsVerify ? null : insecureSocketFactory();
    }

    @Override
    public JsonObject post(String path, Object body) throws IOException, RemoteApiException {
        HttpURLConnection connection = open(base + path, "POST");
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        connection.setDoOutput(true);
        byte[] payload = RemoteJson.write(body).getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(payload.length);
        try (OutputStream out = connection.getOutputStream()) {
            out.write(payload);
        }
        return readEnvelope(connection);
    }

    @Override
    public SseConnection openSse(String instanceId, String lastEventId)
            throws IOException, RemoteApiException {
        String query = "?instanceId=" + URLEncoder.encode(instanceId, StandardCharsets.UTF_8);
        HttpURLConnection connection = open(base + "/commands/stream" + query, "GET");
        connection.setRequestProperty("Accept", "text/event-stream");
        if (lastEventId != null && !lastEventId.isEmpty()) {
            connection.setRequestProperty("Last-Event-ID", lastEventId);
        }
        connection.setReadTimeout(0); // SSE is long-lived; N closes after ~150s.
        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) {
            throw failure(connection, status);
        }
        InputStream stream = connection.getInputStream();
        return new SseConnection(
                new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)));
    }

    private HttpURLConnection open(String url, String method) throws IOException {
        if (base.isEmpty()) {
            throw new IOException("remote.endpoint is not configured");
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        String key = keySupplier.get();
        if (key == null || key.isEmpty()) {
            throw new IOException("No remote api key configured");
        }
        connection.setRequestProperty("Authorization", "Bearer " + key);
        if (connection instanceof HttpsURLConnection https && socketFactory != null) {
            https.setSSLSocketFactory(socketFactory);
            https.setHostnameVerifier((host, session) -> true);
        }
        return connection;
    }

    private JsonObject readEnvelope(HttpURLConnection connection) throws IOException, RemoteApiException {
        int status = connection.getResponseCode();
        InputStream stream = status < 400 ? connection.getInputStream() : connection.getErrorStream();
        String raw = stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        JsonObject envelope = parseOrNull(raw);
        if (status < 200 || status >= 300) {
            throw failure(status, envelope, raw);
        }
        if (envelope == null) {
            throw new RemoteApiException(status, "instance_bad_protocol", "Malformed JSON response");
        }
        if (!RemoteJson.bool(envelope, "success", true)) {
            throw failure(status, envelope, raw);
        }
        var data = envelope.get("data");
        if (data == null || !data.isJsonObject()) {
            return RemoteJson.object();
        }
        return data.getAsJsonObject();
    }

    private static RemoteApiException failure(HttpURLConnection connection, int status) throws IOException {
        InputStream stream = connection.getErrorStream();
        String raw = stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        return failure(status, parseOrNull(raw), raw);
    }

    private static RemoteApiException failure(int status, JsonObject envelope, String raw) {
        String code = envelope == null ? fallbackCode(status) : RemoteJson.string(envelope, "code", fallbackCode(status));
        String message = envelope == null ? "HTTP " + status
                : RemoteJson.string(envelope, "message", "HTTP " + status);
        return new RemoteApiException(status, code,
                sanitize(message, raw));
    }

    private static String fallbackCode(int status) {
        return switch (status) {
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

    /** Never echo request/response bodies verbatim: a failure may include credential details. */
    private static String sanitize(String message, String raw) {
        if (message != null && !message.isBlank()) {
            return message.length() > 256 ? message.substring(0, 256) : message;
        }
        return "Remote request failed (HTTP response " + raw.length() + " bytes)";
    }

    private static JsonObject parseOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            var parsed = com.google.gson.JsonParser.parseString(raw);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static SSLSocketFactory insecureSocketFactory() {
        try {
            TrustManager[] managers = new TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            }};
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, managers, new java.security.SecureRandom());
            return context.getSocketFactory();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot disable TLS verification", e);
        }
    }
}
