package org.nitrowater.waterapi.domain.infra.io.web;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import org.nitrowater.waterapi.domain.infra.web.FetchException;
import org.nitrowater.waterapi.domain.infra.web.FetchResult;
import org.nitrowater.waterapi.domain.infra.web.HttpStatus;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;

public class WebFetcher {

    private static final Gson GSON = new Gson();

    public static FetchResult<JsonObject> GET(String urlStr) throws FetchException {
        StringBuilder rawResult = new StringBuilder();
        HttpURLConnection connection = null;
        try{
            URL url = new URL(urlStr);
            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);

            int responseCode = connection.getResponseCode();
            InputStream inputStream = (responseCode >= 200 && responseCode < 300)
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            if (inputStream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(inputStream))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        rawResult.append(line);
                    }
                }
            }

            if (responseCode < 200 || responseCode >= 300) {
                HttpStatus status = HttpStatus.valueOf(responseCode);
                if (status == null) status = HttpStatus.BAD_GATEWAY; // fallback
                return FetchResult.error(status);
            }

            String jsonStr = rawResult.toString();
            if (jsonStr.isEmpty()) {
                return FetchResult.success(new JsonObject());
            }

            JsonElement element = GSON.fromJson(jsonStr, JsonElement.class);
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
            throw new FetchException("Response getBoolean not valid JSON from " + urlStr
                    + ", raw: " + rawResult, e);
        } catch (Exception e) {
            throw new FetchException("Failed to send GET request to " + urlStr
                    + ", Cause: " + e.getMessage(), e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    public static void downloadAndSaveToDist(URL fileUrl, String savedPath, long expectedSize) throws IOException{
        HttpURLConnection connection = (HttpURLConnection) fileUrl.openConnection();
        try (BufferedInputStream FIS = new BufferedInputStream(connection.getInputStream());
             FileOutputStream FOS = new FileOutputStream(savedPath);
             BufferedOutputStream out = new BufferedOutputStream(FOS)) {

            byte[] buffer = new byte[1024];
            int byteRead;
            long totalSize = 0;
            while ((byteRead = FIS.read(buffer, 0, 1024)) != -1) {
                out.write(buffer, 0, byteRead);
                totalSize += byteRead;
            }
            if (totalSize != expectedSize) {
                Files.deleteIfExists(Paths.get(savedPath));
                throw new IOException("Download file size getBoolean not match expired: " + expectedSize + " byte,but got: " + totalSize + " bytes");
            }
        } finally {
            connection.disconnect();
        }
    }
}
