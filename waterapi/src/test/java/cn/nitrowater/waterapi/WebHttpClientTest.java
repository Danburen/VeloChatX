package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.web.WebHttpClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebHttpClientTest {

    @Test
    void getPostAndStreamRoundTrip() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/echo", exchange -> {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String response = exchange.getRequestHeaders().getFirst("X-Test") + ":" + requestBody;
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(201, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/echo";

        try (WebHttpClient client = new WebHttpClient(
                Duration.ofSeconds(5), Duration.ofSeconds(5), true)) {
            WebHttpClient.Response post = client.postJson(url, Map.of("a", 1), Map.of("X-Test", "yes"));
            assertEquals(201, post.status());
            assertEquals("yes:{\"a\":1}", post.body());

            WebHttpClient.Response get = client.get(url, Map.of("X-Test", "get"));
            assertEquals(201, get.status());
            assertEquals("get:", get.body());

            try (WebHttpClient.StreamResponse stream = client.openStream(url, Map.of("X-Test", "stream"))) {
                assertEquals(201, stream.status());
                assertEquals("stream:", stream.readBody());
            }
        } finally {
            server.stop(0);
        }
    }
}
