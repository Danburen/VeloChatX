package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for resource/key alignment and collection config defaults.
 */
class WaterApiResourceTest {

    // ---------- Map/List config defaults must not shadow the real value ----------

    @Test
    void mapAndListDefaultsReturnActualValues() {
        Map<String, Object> nested = new HashMap<>();
        nested.put("servers", List.of("a", "b"));

        Map<String, Object> root = new HashMap<>();
        root.put("channels", nested);

        FileConfigData data = new FileConfigData(root);

        // Defaults below are immutable Map.of()/List.of(); the real value must still be returned.
        Map<String, Object> channels = data.get("channels", Map.of());
        assertEquals(nested, channels);

        List<String> servers = data.get("channels.servers", List.of());
        assertEquals(List.of("a", "b"), servers);
    }

    // ---------- flat dotted keys (properties entries) must resolve verbatim ----------

    @Test
    void flatDottedKeysResolveLikePropertiesEntries() {
        Map<String, Object> flat = new HashMap<>();
        flat.put("init.config-files-load-message", "loaded");
        flat.put("update.checking-config-update", "checking");

        FileConfigData data = new FileConfigData(flat);

        // Regression: '.' in a flat .properties key must NOT be treated as a nested path,
        // otherwise every dotted KernelMessage key resolves to its default (PLUGIN_MESSAGE_MISSING).
        assertEquals("loaded", data.getString("init.config-files-load-message", "MISSING"));
        assertEquals("checking", data.getString("update.checking-config-update", "MISSING"));
    }

    // ---------- every KernelMessage key must exist in default/*.properties ----------

    @Test
    void allKernelMessageKeysExistInDefaultProperties() throws Exception {
        for (String lang : List.of("en", "zh")) {
            Properties props = new Properties();
            try (InputStream is = getClass().getClassLoader()
                    .getResourceAsStream("default/" + lang + ".properties")) {
                assertNotNull(is, "default/" + lang + ".properties must be on the classpath");
                props.load(new InputStreamReader(is, StandardCharsets.UTF_8));
            }
            for (KernelMessage message : KernelMessage.values()) {
                assertTrue(props.containsKey(message.getKey()),
                        "missing key '" + message.getKey() + "' in default/" + lang + ".properties");
            }
        }
    }
}
