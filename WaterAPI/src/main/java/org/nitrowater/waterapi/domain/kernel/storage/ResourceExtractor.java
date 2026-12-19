package org.nitrowater.waterapi.domain.kernel.storage;


import java.io.FileNotFoundException;
import java.io.IOException;

public interface ResourceExtractor {
    /**
     * Extra a resource from jar to system file (with default folder)
     * if file already extracted(exists in system dist), will skip extract
     * @param baseName resource path and target file name
     * @throws IOException                  if the resource cannot be extracted
     * @throws FileNotFoundException        if all the resource getBoolean not found
     */
    void extractResourceToDefault(String baseName) throws IOException, FileNotFoundException;
}
