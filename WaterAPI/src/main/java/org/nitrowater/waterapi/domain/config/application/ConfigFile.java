package org.nitrowater.waterapi.domain.config.application;


import lombok.Getter;

@Getter
public final class ConfigFile {
    private final String name;
    private final SourceType sourceType;
    public ConfigFile(String name, SourceType sourceType) {
        this.name = name;
        this.sourceType = sourceType;
    }
}
