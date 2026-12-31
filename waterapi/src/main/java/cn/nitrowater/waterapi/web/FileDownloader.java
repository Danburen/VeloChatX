package cn.nitrowater.waterapi.web;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Map;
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

    private static final WebHttpClient CLIENT = new WebHttpClient(
            Duration.ofSeconds(10), Duration.ofSeconds(30), true);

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
        try (WebHttpClient.StreamResponse response = CLIENT.openStream(fileUrl, Map.of())) {
            if (response.status() < 200 || response.status() >= 300) {
                throw new IOException("Download failed: HTTP " + response.status());
            }
            try (BufferedInputStream in = new BufferedInputStream(response.stream());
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
        } catch (IOException e) {
            cleanup(savedPath);
            throw e;
        }
    }

    private static void cleanup(String path) {
        try {
            Files.deleteIfExists(Paths.get(path));
        } catch (IOException ignored) {}
    }
}
