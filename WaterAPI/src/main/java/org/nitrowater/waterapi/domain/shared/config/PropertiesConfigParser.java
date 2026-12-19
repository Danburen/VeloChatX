package org.nitrowater.waterapi.domain.shared.config;

import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Properties;
import java.util.stream.Collectors;

public class PropertiesConfigParser implements ConfigParser {
    @Override
    public HashMap<String, Object> parse(InputStream FIS) throws IOException {
        Properties prop = new Properties();
        try (InputStreamReader reader = new InputStreamReader(FIS, StandardCharsets.UTF_8)) {
            prop.load(reader);
        }
        return prop.entrySet().stream()
                .collect(Collectors.toMap(
                        e -> e.getKey().toString(),
                        e -> e.getValue().toString(),
                        (v1, v2) -> v2,
                        HashMap::new
                ));
    }

    @Override
    public final FileExtension getFileExtension() {
        return FileExtension.PROPERTIES;
    }
}
