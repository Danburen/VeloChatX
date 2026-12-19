package org.nitrowater.waterapi.domain.config.application;

import lombok.Builder;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.Map;

public interface Configuration {

    /**
     * Get data from config file(source file .yml)
     * <p>path separate by "." </p>
     * <p>if it could not get the data from path, this will return default instead of null</p>
     *
     * @param path data key path
     * @param defaultVal default value when get null
     * @return data
     * @throws IllegalArgumentException if the value not can be converted to target type
     */
    <T> T get(String path,@NotNull T defaultVal);

    /**
     * Get a string value from data
     * @param key data key
     * @param defaultValue default value when data not exists
     * @return String data
     */
    String getString(String key, String defaultValue);

    /**
     * Get a boolean value from data
     * @param path data key
     * @param defaultVal default value when data not exists
     * @return {@link Boolean} data
     */
    Boolean getBoolean(String path, Boolean defaultVal);

    /**
     * Temporary set a value, would not change the config file
     * @param key value key path
     * @param val value
     */
    void set(@NotNull String key, Object val);

    /**
     * Load a config file and parse the data to memory
     * <p>re-call this method when called this method before and data was loaded,
     * would overwrite the values</p>
     *
     * @param baseName      base name of file without extension
     * @param sourceType    {@link SourceType}
     * @throws IOException if the config file not exists or cannot be read when fallback fail,or
     *                     only read file read exception
     */
    void load(String baseName, SourceType sourceType) throws IOException;

    /**
     * Reload a config file and parse the data to memory
     * <p>this method will clean all the old key-values map data if recent {@link Configuration#load(String, SourceType)}
     * was called</p>
     *
     * @param baseName      base name of file without extension
     * @param sourceType    {@link SourceType}
     * @throws IOException if the config file not exists or cannot be read when fallback fail,or
     *                     only read file read exception
     */
    void reload(String baseName, SourceType sourceType) throws IOException;
    /**
     * A class to hold the data and file of the config
     */
    @Getter
    @Builder
    final class DataContext{
        private final Map<String, Object> data;
        private final File file;
        public DataContext(Map<String, Object> data, File file) {
            this.data = data;
            this.file = file;
        }
    }
}
