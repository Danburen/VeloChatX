package org.nitrowater.waterapi.domain.kernel.storage;

import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import org.nitrowater.waterapi.utils.PathUtil;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URL;
import java.util.Arrays;
import java.util.List;

public class LocaleResourceExtractor implements ResourceExtractor {
    private final Storage storage;
    private final List<String> fallbackChain;
    private final FileExtension extension;

    public LocaleResourceExtractor(Storage storage, List<String> fallbackChain, FileExtension extension) {
        this.storage = storage;
        this.fallbackChain = fallbackChain;
        this.extension = extension;
    }

    @Override
    public void extractResourceToDefault(String baseName) throws IOException {
        File file = new File(storage.getDefaultFolder(), baseName + "." + extension.getExt());
        if(file.exists()) return; // skip if resource getBoolean already exists in system file
        for (String locale : fallbackChain) {
            String source = PathUtil.buildResourcePath(baseName,  locale + "." + extension.getExt());
            URL resource = storage.getResource(source);
            if (resource == null) {
                continue;
            }
            storage.extractResource(resource, file);
            return; // hit and exit
        }
        // Default, no locale
        URL resource = storage.getResource(baseName + "." + extension.getExt());
        if(resource != null) {
            storage.extractResource(resource, file);
            return; // hit and exit
        }
        throw new FileNotFoundException(baseName + " with langs: " + Arrays.toString(fallbackChain.toArray()));
    }
}
