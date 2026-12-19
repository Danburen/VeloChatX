package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.utils.diff.ConfigDiff;
import org.nitrowater.waterapi.utils.diff.DiffType;
import org.nitrowater.waterapi.utils.diff.YamlConfigDiffer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the semantic config differ, including the list-opaque mode and numeric
 * normalisation used by the config self-update.
 */
class YamlConfigDifferTest {

    @Test
    void listsOpaqueTreatsWholeListAsOneChangedValue() {
        Map<String, Object> base = Map.of("list", List.of("a", "b"));
        Map<String, Object> target = Map.of("list", List.of("a", "c"));

        List<ConfigDiff> perIndex = YamlConfigDiffer.diff(base, target, false);
        assertTrue(perIndex.stream().anyMatch(d ->
                d.getPath().equals("list[1]") && d.getType() == DiffType.CHANGED),
                "per-index mode reports the element that changed");

        List<ConfigDiff> opaque = YamlConfigDiffer.diff(base, target, true);
        assertEquals(1, opaque.size());
        assertEquals("list", opaque.get(0).getPath());
        assertEquals(DiffType.CHANGED, opaque.get(0).getType());
    }

    @Test
    void equalListProducesNoDiffInOpaqueMode() {
        Map<String, Object> base = Map.of("list", List.of("a", "b"));
        Map<String, Object> target = Map.of("list", List.of("a", "b"));
        assertTrue(YamlConfigDiffer.diff(base, target, true).isEmpty());
    }

    @Test
    void numbersOfDifferentBoxedTypesCompareEqual() {
        Map<String, Object> base = Map.of("n", 1000);
        Map<String, Object> target = Map.of("n", 1000.0d);
        assertTrue(YamlConfigDiffer.diff(base, target, true).isEmpty(),
                "1000 and 1000.0 must be treated as equal");
    }

    @Test
    void classifiesAddedRemovedAndChanged() {
        Map<String, Object> base = new LinkedHashMap<>(Map.of("keep", 1, "gone", 2, "chg", 3));
        Map<String, Object> target = new LinkedHashMap<>(Map.of("keep", 1, "chg", 4, "new", 5));

        List<ConfigDiff> diffs = YamlConfigDiffer.diff(base, target, true);

        assertTrue(has(diffs, "gone", DiffType.REMOVED), "user-only key");
        assertTrue(has(diffs, "new", DiffType.ADDED), "missing key");
        assertTrue(has(diffs, "chg", DiffType.CHANGED));
    }

    private static boolean has(List<ConfigDiff> diffs, String path, DiffType type) {
        return diffs.stream().anyMatch(d -> d.getPath().equals(path) && d.getType() == type);
    }

    @Test
    void dynamicPathsSkipWholeSubtree() {
        Map<String, Object> localChannels = new LinkedHashMap<>();
        localChannels.put("login", Map.of("servers", List.of("lobby")));
        Map<String, Object> local = new LinkedHashMap<>();
        local.put("channels", new LinkedHashMap<>(Map.of("channel-list", localChannels)));

        Map<String, Object> shippedChannels = new LinkedHashMap<>();
        shippedChannels.put("login", Map.of("servers", List.of("lobby")));
        shippedChannels.put("survive", Map.of("servers", List.of("server2")));
        Map<String, Object> shipped = new LinkedHashMap<>();
        shipped.put("channels", new LinkedHashMap<>(Map.of("channel-list", shippedChannels)));

        // Without the whitelist the shipped example entry is reported as missing.
        assertTrue(has(YamlConfigDiffer.diff(local, shipped, true),
                        "channels.channel-list.survive", DiffType.ADDED),
                "shipped example entry is reported as missing by default");

        // Whitelisted as a user-owned dynamic collection: no diffs under it at all.
        assertTrue(YamlConfigDiffer.diff(local, shipped, true, Set.of("channels.channel-list")).isEmpty(),
                "dynamic subtree must be ignored entirely");
    }
}
