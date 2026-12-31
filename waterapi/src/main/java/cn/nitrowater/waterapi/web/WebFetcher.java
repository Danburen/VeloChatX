package cn.nitrowater.waterapi.web;

import cn.nitrowater.waterapi.utils.JsonUtil;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.net.URL;
import java.time.Duration;
import java.util.Map;

public class WebFetcher {

    private static final WebHttpClient CLIENT = new WebHttpClient(
            Duration.ofSeconds(5), Duration.ofSeconds(5), true);

    public static FetchResult<JsonObject> GET(String urlStr) throws FetchException {
        try {
            WebHttpClient.Response response = CLIENT.get(urlStr, Map.of());
            if (response.status() < 200 || response.status() >= 300) {
                HttpStatus status = HttpStatus.valueOf(response.status());
                if (status == null) status = HttpStatus.BAD_GATEWAY; // fallback
                return FetchResult.error(status);
            }

            String jsonStr = response.body();
            if (jsonStr.isEmpty()) {
                return FetchResult.success(new JsonObject());
            }

            JsonElement element = JsonUtil.parse(jsonStr);
            if (element == null || element.isJsonNull()) {
                return FetchResult.success(new JsonObject());
            }

            if (element.isJsonArray()) {
                JsonObject wrapper = new JsonObject();
                wrapper.add("data", element);
                return FetchResult.success(wrapper);
            }
            return FetchResult.success(element.getAsJsonObject());
        } catch (JsonSyntaxException e) {
            throw new FetchException("Response is not valid JSON from " + urlStr, e);
        } catch (Exception e) {
            throw new FetchException("Failed to send GET request to " + urlStr
                    + ", Cause: " + e.getMessage(), e);
        }
    }

    public static void downloadAndSaveToDist(URL fileUrl, String savedPath, long expectedSize) throws IOException {
        FileDownloader.downloadAndSaveToDisk(fileUrl.toString(), savedPath, expectedSize);
    }
}
