package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Guards dual-read resolution ({@link ConfigData#getResolvedLegacyValue}) — the sink for the
 * former proxy-display helper (deleted with BindingRules) used by VeloChatX
 * {@code ServerServiceImpl#getProxyDisplay}.
 */
class FileConfigDataLegacyValueTest {

    @Test
    void legacyValueWinsWhenPresent() {
        ConfigData data = fileData(
                "server-display.proxy", "[legacy]",
                "server.proxy", "[new]");

        assertEquals("[legacy]",
                data.getResolvedLegacyValue("server-display.proxy", "server.proxy", "[fallback]"));
    }

    @Test
    void newValueUsedWhenLegacyAbsent() {
        ConfigData data = fileData("server.proxy", "[new]");

        assertEquals("[new]",
                data.getResolvedLegacyValue("server-display.proxy", "server.proxy", "[fallback]"));
    }

    @Test
    void defaultWhenBothKeysAbsent() {
        ConfigData data = fileData();

        assertEquals("[fallback]",
                data.getResolvedLegacyValue("server-display.proxy", "server.proxy", "[fallback]"));
    }

    @Test
    void explicitEmptyStringIsKeptAsPresentValue() {
        // Current contract: only null means "absent". Empty string is a present value.
        // The deleted resolveProxyDisplay treated "" as absent — see architecture notes;
        // flip this assertion if blank is redefined as absent.
        ConfigData data = fileData(
                "server-display.proxy", "",
                "server.proxy", "[new]");

        assertEquals("",
                data.getResolvedLegacyValue("server-display.proxy", "server.proxy", "[fallback]"));
    }

    @Test
    void nestedPathsResolveLikeGetRaw() {
        Map<String, Object> root = new HashMap<>();
        Map<String, Object> display = new HashMap<>();
        display.put("proxy", "[legacy]");
        root.put("server-display", display);

        ConfigData data = new FileConfigData(root);

        assertEquals("[legacy]",
                data.getResolvedLegacyValue("server-display.proxy", "server.proxy", "[fallback]"));
    }

    @Test
    void defaultReturnedWhenLegacyNullAndNewMissing() {
        ConfigData data = fileData("server-display.proxy", null);

        assertNull(data.getRaw("server-display.proxy"));
        assertEquals("[fallback]",
                data.getResolvedLegacyValue("server-display.proxy", "server.proxy", "[fallback]"));
    }

    @Test
    void worksForNonStringTypes() {
        ConfigData data = fileData("legacy.count", 1, "new.count", 2);

        assertEquals(1, data.<Integer>getResolvedLegacyValue("legacy.count", "new.count", 0));
        assertEquals(2, data.<Integer>getResolvedLegacyValue("missing.a", "new.count", 0));
        assertEquals(0, data.<Integer>getResolvedLegacyValue("missing.a", "missing.b", 0));
    }

    private static ConfigData fileData(Object... kv) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return new FileConfigData(map);
    }
}
