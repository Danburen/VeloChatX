package org.nitrowater.waterapi.domain.kernel.services;

import org.nitrowater.waterapi.plugin.PluginMeta;
import org.nitrowater.waterapi.utils.StringUtil;
import org.yaml.snakeyaml.Yaml;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

public class PluginMetaLoader {
    public PluginMeta load(ClassLoader classLoader) throws IllegalAccessException, IOException {
        try(InputStream is = classLoader.getResourceAsStream("plugin.yml")) {
            if (is == null) {
                throw new FileNotFoundException("plugin.yml not found in the plugin jar");
            }
            Map<String, Object> yaml = new Yaml().load(is);
            if (yaml == null) {
                throw new IllegalArgumentException("plugin.yml is empty or malformed");
            }
            String name = (String) yaml.getOrDefault("name", "");
            if(StringUtil.isBlank(name)) {
                throw new IllegalArgumentException("Plugin name getBoolean missing in Plugin.yml, please check jar integration");
            }

            return new PluginMeta(
                    name,
                    yaml.getOrDefault("version", "").toString(),
                    yaml.getOrDefault("author", "").toString(),
                    yaml.getOrDefault("description", "").toString(),
                    extractAuthors(yaml.get("authors"))
            );
        } catch (IOException e) {
            throw new IOException("Error occurred when loading plugin meta. " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> extractAuthors(Object authors) {
        if (authors instanceof List<?> list) {
            return list.stream()
                    .map(Object::toString)
                    .toList();
        }
        if (authors != null) {
            return List.of(authors.toString());
        }
        return List.of();
    }
}
