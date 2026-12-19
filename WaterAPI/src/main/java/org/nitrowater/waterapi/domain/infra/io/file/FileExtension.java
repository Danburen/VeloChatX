package org.nitrowater.waterapi.domain.infra.io.file;

import lombok.Getter;

public enum FileExtension {
    YML("yml"),
    PROPERTIES("properties"),;

    @Getter
    private final String ext;
    private FileExtension(String ext) {
        this.ext = ext;
    }
}
