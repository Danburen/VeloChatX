package org.nitrowater.waterapi.domain.kernel;

import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.config.application.SourceType;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public interface ConfigLoader {
    /**
     * Load a config file and parse the data to memory
     * <p>re-call this method when called this method before and data was loaded,
     * would overwrite the values</p>
     *
     * @param origin     {@link ConfigData} origin data, if not null, will compare the file path with the new file path,
     *                   if not equals, will log the change. origin data will be overwritten with new values if key
     *                   already exists
     * @param baseName   base name of file without extension
     * @param sourceType {@link SourceType}
     * @return configData {@link ConfigData} updated or created data
     * @throws IOException if the config file not exists or cannot be read when fallback fail,or
     *                     only read file read exception
     */
    ConfigData load(ConfigData origin, String baseName, SourceType sourceType) throws IOException;

    /**
     * Load a config file and parse the data to memory
     * <p>re-call this method when called this method before and data was loaded,
     * would overwrite the values</p>
     *
     * @param baseName   base name of file without extension
     * @param sourceType {@link SourceType}
     * @throws IOException if the config file not exists or cannot be read when fallback fail,or
     *                     only read file read exception
     */
    ConfigData load(String baseName, SourceType sourceType) throws IOException;

    ConfigData load(String baseName, SourceType sourceType, Locale locale) throws IOException;

    /**
     * Load all config files to config data, the config files behind the front will overwrite value if key already exists
     * while loading
     * @param sourceType    {@link SourceType}
     * @param baseNames     {@link String} base names of files without extension
     * @return              {@link ConfigData} updated or created data
     * @throws IOException  if the config file not exists or cannot be read when fallback fail,or
     *                      only read file read exception
     */
    ConfigData loadAll( SourceType sourceType, String... baseNames) throws IOException;

    /**
     * Extract the shipped default resource (when the file is missing) and load the file.
     * <p>Combines "create on first run" and "read" into one operation so callers do not need
     * to extract the resource themselves.</p>
     *
     * @param baseName      base name of file without extension
     * @param languageChain language chain used to locate the default resource
     * @return loaded config data
     * @throws IOException if extraction or loading fails
     */
    ConfigData loadOrCreate(String baseName, List<String> languageChain) throws IOException;


}
