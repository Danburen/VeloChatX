package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.kernel.services.PluginMetaLoader;
import org.nitrowater.waterapi.plugin.PluginMeta;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies that plugin metadata (used by the startup banner) is read from {@code plugin.yml}.
 */
class PluginMetaLoaderTest {

    @Test
    void loadsPluginMetaFromPluginYml() throws Exception {
        File dir = Files.createTempDirectory("waterapi-meta").toFile();
        File pluginYml = new File(dir, "plugin.yml");
        Files.writeString(pluginYml.toPath(),
                "name: DemoPlugin\n"
                        + "version: 1.2.3\n"
                        + "author: someone\n"
                        + "description: demo plugin\n");

        try (URLClassLoader classLoader = new URLClassLoader(new URL[]{dir.toURI().toURL()})) {
            PluginMeta meta = new PluginMetaLoader().load(classLoader);

            assertEquals("DemoPlugin", meta.getName());
            assertEquals("1.2.3", meta.getVersion());
            assertEquals("someone", meta.getAuthor());
            assertEquals("demo plugin", meta.getDescription());
        }
    }
}
