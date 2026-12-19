package org.nitrowater.waterapi.domain.infra.io.web;

import org.nitrowater.waterapi.domain.infra.web.DownloadResult;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileDownloader {

    // specification download thread pool
    private static final ExecutorService DOWNLOAD_POOL =
            Executors.newFixedThreadPool(4, r -> {
                Thread t = new Thread(r, "download-pool");
                t.setDaemon(true);
                return t;
            });

    /**
     * Download file synchronize
     *
     * @param fileUrl      file url
     * @param savedPath    save path
     * @param expectedSize expected size, -1 represent no validation
     * @return CompletableFuture
     */
    public static CompletableFuture<DownloadResult> downloadAsync(
            String fileUrl, String savedPath, long expectedSize) {

        return CompletableFuture.supplyAsync(() -> {
            try {
                downloadAndSaveToDisk(fileUrl, savedPath, expectedSize);
                long actualSize = Files.size(Paths.get(savedPath));
                return DownloadResult.success(savedPath, actualSize, expectedSize);

            } catch (IOException e) {
                // clean useless file path
                cleanup(savedPath);
                return DownloadResult.failed(savedPath, expectedSize,
                        "Download failed: " + e.getMessage(), e);
            }
        }, DOWNLOAD_POOL);
    }

    public static void downloadAndSaveToDisk(String fileUrl, String savedPath, long expectedSize)
            throws IOException {

        HttpURLConnection connection = null;
        try {
            URL url = new URL(fileUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);

            try (BufferedInputStream in = new BufferedInputStream(connection.getInputStream());
                 BufferedOutputStream out = new BufferedOutputStream(
                         new FileOutputStream(savedPath))) {
                byte[] buffer = new byte[8192];  // 8KB buffer
                int bytesRead;
                long totalSize = 0;
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                    totalSize += bytesRead;
                }
                if (expectedSize > 0 && totalSize != expectedSize) {
                    throw new IOException(
                            String.format(
                                    "Size mismatch: expected %d bytes, got %d bytes",
                                    expectedSize,
                                    totalSize
                            )
                    );
                }
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static void cleanup(String path) {
        try {
            Files.deleteIfExists(Paths.get(path));
        } catch (IOException ignored) {}
    }
}