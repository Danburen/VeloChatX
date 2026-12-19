package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.utils.diff.YamlTextIndex;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests for the indentation-based block index used by the comment-preserving merger.
 */
class YamlTextIndexTest {

    @Test
    void indexesNestedKeysWithPathsAndLineRanges() {
        YamlTextIndex index = YamlTextIndex.of(List.of(
                "config-version: 2.0.2",   // 0
                "tab-list:",               // 1
                "  enable: true",          // 2
                "  refresh-ratio: 0.5",    // 3
                "  sub:",                  // 4
                "    x: 1",                // 5
                "other: 2"                 // 6
        ));

        assertNotNull(index.get("config-version"));
        assertEquals(0, index.get("config-version").getKeyLine());

        YamlTextIndex.Block tab = index.get("tab-list");
        assertNotNull(tab);
        assertEquals(1, tab.getKeyLine());
        assertEquals(6, tab.getEndLine(), "block spans up to the next top-level key");
        assertNotNull(index.get("tab-list.enable"));
        assertNotNull(index.get("tab-list.sub.x"));
        assertEquals(6, index.get("other").getKeyLine());
    }

    @Test
    void attachesLeadingCommentsToFollowingKey() {
        YamlTextIndex index = YamlTextIndex.of(List.of(
                "# a comment",  // 0
                "# another",    // 1
                "enable: true"  // 2
        ));

        YamlTextIndex.Block block = index.get("enable");
        assertNotNull(block);
        assertEquals(0, block.getStartLine(), "leading comments belong to the following key");
        assertEquals(2, block.getKeyLine());
    }

    @Test
    void listItemsAreOpaqueAndNotIndexed() {
        YamlTextIndex index = YamlTextIndex.of(List.of(
                "channels:",     // 0
                "  servers:",    // 1
                "    - lobby",   // 2
                "    - games"    // 3
        ));

        assertNotNull(index.get("channels.servers"));
        assertNull(index.get("channels.servers.lobby"), "list items must not be indexed as keys");
        assertEquals(4, index.get("channels").getEndLine());
    }
}
