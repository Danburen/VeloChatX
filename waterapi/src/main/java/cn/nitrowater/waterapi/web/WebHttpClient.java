package cn.nitrowater.waterapi.web;

import cn.nitrowater.waterapi.utils.JsonUtil;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Small synchronous HTTP helper built on JDK {@link java.net.http.HttpClient}.
 * <p>
 * The wrapper covers JSON GET/POST, long-lived SSE streams and error-body inspection without
 * pulling a third-party HTTP library into plugins. HTTP error statuses are returned to the caller
 * instead of being thrown, so each protocol layer can decode its own error envelope.
 * </p>
 *
 * @since 2.3.0
 */
public final class WebHttpClient implements Closeable {

    private final java.net.http.HttpClient client;
    private final Duration requestTimeout;

    /**
     * Creates a client.
     *
     * @param connectTimeout connection timeout
     * @param requestTimeout timeout for non-streaming requests
     * @param tlsVerify whether TLS certificates and hostnames are verified
     * @since 2.3.0
     */
    public WebHttpClient(Duration connectTimeout, Duration requestTimeout, boolean tlsVerify) {
        this.requestTimeout = Objects.requireNonNull(requestTimeout, "requestTimeout");
        java.net.http.HttpClient.Builder builder = java.net.http.HttpClient.newBuilder()
                .connectTimeout(Objects.requireNonNull(connectTimeout, "connectTimeout"));
        if (!tlsVerify) {
            builder.sslContext(insecureSslContext());
            SSLParameters parameters = new SSLParameters();
            parameters.setEndpointIdentificationAlgorithm("");
            builder.sslParameters(parameters);
        }
        this.client = builder.build();
    }

    /**
     * Sends a GET request and reads the response body as UTF-8 text.
     *
     * @param url absolute request URL
     * @param headers extra request headers, may be {@code null}
     * @return status code and response body
     * @throws IOException when the request cannot be sent
     * @since 2.3.0
     */
    public Response get(String url, Map<String, String> headers) throws IOException {
        HttpRequest request = requestBuilder(url, headers).timeout(requestTimeout).GET().build();
        return send(request);
    }

    /**
     * Sends a JSON POST request and reads the response body as UTF-8 text.
     *
     * @param url absolute request URL
     * @param body request body serialized with {@link JsonUtil#write(Object)}
     * @param headers extra request headers, may be {@code null}
     * @return status code and response body
     * @throws IOException when the request cannot be sent
     * @since 2.3.0
     */
    public Response postJson(String url, Object body, Map<String, String> headers) throws IOException {
        HttpRequest request = requestBuilder(url, headers)
                .timeout(requestTimeout)
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.write(body), StandardCharsets.UTF_8))
                .build();
        return send(request);
    }

    /**
     * Opens a GET response stream without a request timeout, suitable for SSE or file downloads.
     * The caller owns the returned stream and must close it.
     *
     * @param url absolute request URL
     * @param headers extra request headers, may be {@code null}
     * @return status code and raw response stream
     * @throws IOException when the request cannot be sent
     * @since 2.3.0
     */
    public StreamResponse openStream(String url, Map<String, String> headers) throws IOException {
        HttpRequest request = requestBuilder(url, headers).GET().build();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            return new StreamResponse(response.statusCode(), response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Interrupted while opening HTTP stream");
        }
    }

    private static HttpRequest.Builder requestBuilder(String url, Map<String, String> headers)
            throws IOException {
        HttpRequest.Builder builder;
        try {
            builder = HttpRequest.newBuilder(URI.create(url));
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid URL: " + url, e);
        }
        if (headers != null) {
            for (Map.Entry<String, String> header : headers.entrySet()) {
                if (header.getKey() != null && header.getValue() != null) {
                    builder.header(header.getKey(), header.getValue());
                }
            }
        }
        return builder;
    }

    private Response send(HttpRequest request) throws IOException {
        try {
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Response(response.statusCode(), response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Interrupted while sending HTTP request");
        }
    }

    private static SSLContext insecureSslContext() {
        try {
            TrustManager[] managers = {new X509TrustManager() {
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
            context.init(null, managers, new SecureRandom());
            return context;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot disable TLS verification", e);
        }
    }

    /**
     * Releases the client's resources.
     *
     * @since 2.3.0
     */
    @Override
    public void close() {
        client.close();
    }

    /**
     * Buffered HTTP response body.
     *
     * @param status HTTP status code
     * @param body UTF-8 response body
     * @since 2.3.0
     */
    public record Response(int status, String body) {
    }

    /**
     * Streaming HTTP response; closing it releases the underlying response stream.
     *
     * @since 2.3.0
     */
    public static final class StreamResponse implements Closeable {
        private final int status;
        private final InputStream stream;

        public StreamResponse(int status, InputStream stream) {
            this.status = status;
            this.stream = stream;
        }

        /**
         * @return HTTP status code
         */
        public int status() {
            return status;
        }

        /**
         * @return raw response stream; the caller owns it
         */
        public InputStream stream() {
            return stream;
        }

        /**
         * Reads the remaining response body as UTF-8 text and closes the stream.
         *
         * @return response body
         * @throws IOException when reading fails
         */
        public String readBody() throws IOException {
            try (InputStream in = stream) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        @Override
        public void close() throws IOException {
            stream.close();
        }
    }
}
