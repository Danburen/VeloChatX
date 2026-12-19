package org.nitrowater.waterapi.domain.infra.web;

import lombok.Getter;

import java.net.URL;

@Getter
public final class DownloadableFile {
    private final long fileSize;
    private final String fileName;
    private final URL downloadLink;

    public DownloadableFile(String fileName, long fileSize, URL downloadLink) {
        this.fileSize = fileSize;
        this.fileName = fileName;
        this.downloadLink = downloadLink;
    }
}
