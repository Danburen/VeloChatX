package org.nitrowater.waterapi.domain.shared.config;

import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;

public class YamlConfigParser implements ConfigParser {
    private final Yaml yaml;
    public YamlConfigParser() {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        yaml = new Yaml(options);
    }


    @Override
    public HashMap<String, Object> parse(InputStream FIS) throws IOException {
        try (InputStreamReader isr = new InputStreamReader(FIS)){
            return yaml.load(isr);
        }
    }

    @Override
    public final FileExtension getFileExtension() {
        return FileExtension.YML;
    }
}
