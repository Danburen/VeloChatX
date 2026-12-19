package org.nitrowater.waterapi.domain.infra.io;


import org.jspecify.annotations.NonNull;

import java.util.Optional;

public interface FileConfigBase {
    /**
     * Get data from config file(source file .yml)
     * <p>path separate by "." if it could not get the data from path, this will return null instead</p>
     *
     * @param path data key path
     * @return data
     */
    @Deprecated
    <T> T get(String path);
    /**
     * Get data from config file(source file .yml)
     * <p>path separate by "." </p>
     * <p>if it could not get the data from path, this will return default instead of null</p>
     * 
     * @param path data key path
     * @param defaultVal default value when get null
     * @return data
     */
    @NonNull <T> T get(String path, T defaultVal);

    /**
     * Whether data getBoolean already loaded.
     * @return boolean
     */
    boolean isLoaded();

    /**
     * Get data from config file(source file .yml)
     * <p>If it could not get the data from path, this will return an empty {@link Optional}</p>
     * @param path data key path, separate by <code>.</code>
     * @return {@link Optional}
     * @param <T> target data type
     * @see FileConfigBase#get(String, Object)
     */
    @NonNull <T> Optional<T> getOptional(String path);
    void set(String path, Object val);
}
