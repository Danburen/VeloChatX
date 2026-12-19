package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.utils.diff.YamlConfigMerger;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards {@link YamlConfigMerger#mergeDataDiff}: a before→after data difference applied as a
 * comment-preserving text patch (the engine behind config migrations).
 */
class YamlConfigMergerDataDiffTest {

    @Test
    void removesAddedAndKeepsComments() {
        List<String> lines = List.of(
                "# top comment",
                "keep:",
                "  # keep child comment",
                "  b: 2",
                "old:",
                "  a: 1");

        Map<String, Object> before = Map.of(
                "keep", Map.of("b", 2),
                "old", Map.of("a", 1));
        Map<String, Object> after = Map.of(
                "keep", Map.of("b", 2),
                "fresh", Map.of("x", 1, "y", List.of(1, 2)));

        List<String> merged = YamlConfigMerger.mergeDataDiff(lines, before, after, Set.of(), null);
        String text = String.join("\n", merged);

        // comments on kept keys survive
        assertTrue(text.contains("# top comment"), text);
        assertTrue(text.contains("# keep child comment"), text);
        assertTrue(text.contains("b: 2"), text);
        // removed block is gone
        assertFalse(text.contains("old:"), text);
        assertFalse(text.contains("a: 1"), text);
        // added block is generated
        assertTrue(text.contains("fresh:"), text);
        assertTrue(text.contains("x: 1"), text);
        assertTrue(text.contains("y:"), text);
        assertTrue(text.contains("- 1"), text);
    }

    @Test
    void headerIsPrepended() {
        List<String> merged = YamlConfigMerger.mergeDataDiff(
                List.of("a: 1"),
                Map.of("a", 1),
                Map.of("a", 1, "b", 2),
                Set.of(),
                List.of("# migrated"));

        assertTrue(String.join("\n", merged).startsWith("# migrated"), merged.toString());
    }
}
