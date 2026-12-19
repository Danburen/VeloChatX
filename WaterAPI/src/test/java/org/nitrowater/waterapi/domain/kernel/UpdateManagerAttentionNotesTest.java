package org.nitrowater.waterapi.domain.kernel;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.audit.ConfigNote;
import org.nitrowater.waterapi.domain.config.migration.MigrationResult;
import org.nitrowater.waterapi.domain.kernel.services.meta.ConfigFileVersionMeta;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.shared.common.SemVer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the per-file merge of version / missing-key / migration attention notes so one
 * upgrade produces one line (and one remedy), not three parallel suggestions.
 */
class UpdateManagerAttentionNotesTest {

    @Test
    void versionMissingAndMigrationCollapseIntoOneUpdateNote() {
        List<ConfigNote> notes = UpdateManager.composeAttentionNotes(
                "/velochatx",
                List.of(versionMeta("config", "2.0.2", "2.1.0")),
                List.of(new UpdateManager.MissingKeysIssue("config", List.of("server"))),
                List.of(new MigrationResult("config", "2.0.2", "2.1.0", true)),
                messages());

        assertEquals(1, notes.size(), "one merged note per file, got: " + notes);
        ConfigNote note = notes.get(0);
        assertEquals("/velochatx config update", note.remedy());
        assertTrue(note.message().contains("config"), note.message());
        assertTrue(note.message().contains("2.1.0"), note.message());
        assertTrue(note.message().contains("server"), note.message());
    }

    @Test
    void migrationOnlyKeepsMigrateRemedy() {
        List<ConfigNote> notes = UpdateManager.composeAttentionNotes(
                "/velochatx",
                List.of(),
                List.of(),
                List.of(new MigrationResult("config", "2.0.2", "2.1.0", true)),
                messages());

        assertEquals(1, notes.size());
        assertEquals("/velochatx config migration config", notes.get(0).remedy());
        assertTrue(notes.get(0).message().contains("2.0.2"), notes.get(0).message());
    }

    @Test
    void missingKeysOnlyKeepsUpdateRemedy() {
        List<ConfigNote> notes = UpdateManager.composeAttentionNotes(
                "/velochatx",
                List.of(),
                List.of(new UpdateManager.MissingKeysIssue("config", List.of("server"))),
                List.of(),
                messages());

        assertEquals(1, notes.size());
        assertEquals("/velochatx config update", notes.get(0).remedy());
        assertTrue(notes.get(0).message().contains("server"), notes.get(0).message());
    }

    @Test
    void noSignalsYieldsNoNotes() {
        List<ConfigNote> notes = UpdateManager.composeAttentionNotes(
                "/velochatx", List.of(), List.of(), List.of(), messages());
        assertTrue(notes.isEmpty());
    }

    @Test
    void pendingMigrationWithoutChangesIsIgnored() {
        List<ConfigNote> notes = UpdateManager.composeAttentionNotes(
                "/velochatx",
                List.of(),
                List.of(),
                List.of(MigrationResult.none("config")),
                messages());
        assertTrue(notes.isEmpty());
    }

    private static ConfigFileVersionMeta versionMeta(String basename, String current, String latest) {
        return new ConfigFileVersionMeta(basename, SemVer.parse(current), SemVer.parse(latest), false);
    }

    /** Deterministic templates so assertions do not depend on the locale properties. */
    private static UpdateManager.MessageFn messages() {
        return (key, args) -> switch (key) {
            case CONFIG_UPGRADE_NEEDED ->
                    "config file " + args[0] + " needs upgrade to " + args[1];
            case CONFIG_UPGRADE_MISSING_KEYS -> "; missing keys: " + args[0];
            case CONFIG_UPGRADE_MIGRATION -> "; includes structural migration";
            case CONFIG_VERSION_OUTDATED ->
                    "config file " + args[0] + " outdated (" + args[1] + " -> " + args[2] + ")";
            case CONFIG_MISSING_KEYS -> "missing keys in " + args[0] + ": " + args[1];
            case CONFIG_MIGRATION_PENDING ->
                    "migration pending for " + args[0] + " (" + args[1] + " -> " + args[2] + ")";
            case CONFIG_VERSION_INCOMPATIBLE ->
                    "config file " + args[0] + " newer (" + args[1] + " -> " + args[2] + ")";
            default -> key.getKey();
        };
    }
}
