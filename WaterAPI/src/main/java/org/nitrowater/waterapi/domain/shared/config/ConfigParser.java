package org.nitrowater.waterapi.domain.shared.config;

import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;

public interface ConfigParser {
    HashMap<String, Object> parse(InputStream FIS) throws IOException;
    FileExtension getFileExtension();
}
