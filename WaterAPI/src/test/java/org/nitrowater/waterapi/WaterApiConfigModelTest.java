package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.application.SourceType;
import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.infra.io.resource.ResourceAccessor;
import org.nitrowater.waterapi.domain.kernel.FileConfigLoader;
import org.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import org.nitrowater.waterapi.domain.model.UPlayer;
import org.nitrowater.waterapi.domain.model.UServer;
import org.nitrowater.waterapi.domain.model.WProxyServer;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.YamlConfigParser;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for the second review pass: model layer + config resource loading.
 */
class WaterApiConfigModelTest {

    // ---------- UServer.getPlayers() must tolerate immutable proxy results ----------

    @Test
    void getPlayersRefreshesInPlaceWithoutThrowing() {
        List<UPlayer> firstCall = new ArrayList<>();   // mutable, but must not be used directly
        List<UPlayer> secondCall = List.of();          // immutable -> old code threw on clear()

        AtomicInteger calls = new AtomicInteger();
        WProxyServer proxy = new WProxyServer() {
            @Override
            public List<UServer> getAllRegisteredServers() {
                return List.of();
            }

            @Override
            public boolean isServerRegistered(String name) {
                return true;
            }

            @Override
            public List<UPlayer> getServerCurrentUsers(String serverName) {
                return calls.getAndIncrement() == 0 ? firstCall : secondCall;
            }

            @Override
            public List<UPlayer> getAllOnlinePlayers() {
                return List.of();
            }

            @Override
            public Optional<UPlayer> getPlayer(UUID playerUuid) {
                return Optional.empty();
            }

            @Override
            public Optional<UPlayer> getPlayer(String name) {
                return Optional.empty();
            }

            @Override
            @SuppressWarnings("unchecked")
            public <T> T toNative() {
                return null;
            }
        };

        UServer server = new UServer("lobby", "Lobby", proxy);

        assertDoesNotThrow(server::getPlayers, "refreshing from an immutable proxy list must not throw");
        assertEquals(0, server.getPlayers().size());
    }

    // ---------- RESOURCE_ONLY must not require an on-disk file ----------

    @Test
    void resourceOnlyLoadsFromClasspathWithoutDiskFile() throws Exception {
        File resourceFile = File.createTempFile("waterapi-res", ".yml");
        Files.writeString(resourceFile.toPath(), "config-version: 1.2.3\nname: demo\n");
        File dataFolder = Files.createTempDirectory("waterapi-data").toFile();

        ResourceAccessor accessor = new ResourceAccessor() {
            @Override
            public boolean isResourceExists(String resourcePath) {
                return "demo/res.yml".equals(resourcePath);
            }

            @Override
            public String getJarPath() {
                return "";
            }

            @Override
            public URL getResourceAsUrl(String source) {
                try {
                    return "demo/res.yml".equals(source) ? resourceFile.toURI().toURL() : null;
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            public String sniffConfigContext(InputStream is, String key) {
                return null;
            }
        };

        Storage storage = new Storage(null, accessor, dataFolder);
        FileConfigLoader loader = new FileConfigLoader(
                new JavaLoggerServiceImpl("waterapi-test"),
                new YamlConfigParser(),
                storage,
                dataFolder
        );

        // The file dataFolder/demo/res.yml does NOT exist; the resource must still load.
        ConfigData data = loader.load("demo/res", SourceType.RESOURCE_ONLY);

        assertEquals("demo", data.getString("name", ""));
        assertEquals("1.2.3", data.getString("config-version", ""));
    }

    @Test
    void resourceOnlyMissingResourceThrowsIOException() throws Exception {
        File dataFolder = Files.createTempDirectory("waterapi-data-missing").toFile();
        ResourceAccessor accessor = new ResourceAccessor() {
            @Override
            public boolean isResourceExists(String resourcePath) {
                return false;
            }

            @Override
            public String getJarPath() {
                return "";
            }

            @Override
            public URL getResourceAsUrl(String source) {
                return null;
            }

            @Override
            public String sniffConfigContext(InputStream is, String key) {
                return null;
            }
        };

        Storage storage = new Storage(null, accessor, dataFolder);
        FileConfigLoader loader = new FileConfigLoader(
                new JavaLoggerServiceImpl("waterapi-test"),
                new YamlConfigParser(),
                storage,
                dataFolder
        );

        // Must be a checked IOException (not a NullPointerException).
        assertThrows(java.io.IOException.class,
                () -> loader.load("demo/missing", SourceType.RESOURCE_ONLY));
    }
}
