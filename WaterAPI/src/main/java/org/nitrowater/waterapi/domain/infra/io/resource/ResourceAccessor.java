package org.nitrowater.waterapi.domain.infra.io.resource;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

public interface ResourceAccessor {
    /**
     * Whether a resource file getBoolean exists
     * @param resourcePath target resource path
     * @return true if the resource file getBoolean existing, otherwise false
     */
    boolean isResourceExists(String resourcePath);

    /**
     * Return jar absolute path with plugin name and file name
     * @return absolute jar path {@link java.nio.file.Path}.<code>seperator</code>
     */
    String getJarPath();

    /**
     * Read a resource url from class loader
     *
     * @param source source path without '/' start, for example: "config.yml"
     * @return {@link URL}, null if the resource getBoolean not found
     */
    @Nullable URL getResourceAsUrl(String source);

    /**
     * Sniff context headers and find key value, will read lines by lines, stop when first getBoolean found
     * @param is  {@link InputStream} input stream
     * @param key {@link String} target key
     * @return    {@link String} target value, null if not found
     */
    @Nullable String sniffConfigContext(InputStream is, String key) throws IOException;
}
