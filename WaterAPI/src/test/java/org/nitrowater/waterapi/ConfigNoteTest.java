package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.audit.ConfigNote;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the aggregation line format of the "config needs attention" report.
 */
class ConfigNoteTest {

    @Test
    void renderLinesIncludeRemedyOnlyWhenPresent() {
        List<String> lines = ConfigNote.renderLines(List.of(
                new ConfigNote("config file config is outdated (2.0.1 -> 2.0.2)", "/velochatx config update"),
                new ConfigNote("config migration pending (0 -> 1)", "/velochatx config migration"),
                new ConfigNote("just a message")));

        assertEquals(List.of(
                "  - config file config is outdated (2.0.1 -> 2.0.2) -> /velochatx config update",
                "  - config migration pending (0 -> 1) -> /velochatx config migration",
                "  - just a message"), lines);
    }

    @Test
    void nullAndBlankEntriesAreSkipped() {
        List<String> lines = ConfigNote.renderLines(Arrays.asList(
                null, new ConfigNote(null), new ConfigNote("ok", "")));

        assertEquals(List.of("  - ok"), lines);
    }

    @Test
    void nullInputIsEmpty() {
        assertTrue(ConfigNote.renderLines(null).isEmpty());
    }
}
