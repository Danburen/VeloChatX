package org.nitrowater.waterapi.domain.config.application;

public enum SourceType {
    /**
     * File first and resource as fallback
     * <p>resource won't be load to data if file load success</p>
     */
    DEFAULT_FFRF,
    RESOURCE_ONLY,
    FILE_ONLY,
    /**
     * Load both file and resources
     * <p>File load file and load resource, the resource data may overwrite values
     * that file loaded before</p>
     */
    BOTH_FILE_AND_RESOURCE,
}
