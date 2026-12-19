package org.nitrowater.waterapi.domain.infra.web;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class DownloadResult {
    private final boolean success;
    private final String savedPath;
    private final long actualSize;
    private final long expectedSize;
    private final String errorMessage;
    private final Exception exception;

    public static DownloadResult success(String path, long actual, long expected) {
        return DownloadResult.builder()
                .success(true)
                .savedPath(path)
                .actualSize(actual)
                .expectedSize(expected)
                .build();
    }

    public static DownloadResult failed(String path, long expected, String msg, Exception ex) {
        return DownloadResult.builder()
                .success(false)
                .savedPath(path)
                .expectedSize(expected)
                .errorMessage(msg)
                .exception(ex)
                .build();
    }
}