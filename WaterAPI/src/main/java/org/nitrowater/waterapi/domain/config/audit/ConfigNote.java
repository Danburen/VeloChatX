package org.nitrowater.waterapi.domain.config.audit;

import java.util.ArrayList;
import java.util.List;

/**
 * One line of the aggregated "config needs attention" report: a human-readable {@code message}
 * and an optional {@code remedy} command that fixes it.
 * <p>Checks contribute notes; the presenter ({@code Kernel#checkConfigContent}) only renders
 * them, so new config checks can be appended without touching the presentation.</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public record ConfigNote(String message, String remedy) {

    /** A note without a remedy command. */
    public ConfigNote(String message) {
        this(message, null);
    }

    /**
     * Render notes as indented child lines, ready to log under the attention header.
     *
     * @param notes the notes (maybe {@code null})
     * @return the formatted lines ({@code "  - message -> remedy"}), never {@code null}
     */
    public static List<String> renderLines(List<ConfigNote> notes) {
        List<String> out = new ArrayList<>();
        if (notes == null) {
            return out;
        }
        for (ConfigNote note : notes) {
            if (note == null || note.message() == null) {
                continue;
            }
            boolean hasRemedy = note.remedy() != null && !note.remedy().isBlank();
            out.add("  - " + note.message() + (hasRemedy ? " -> " + note.remedy() : ""));
        }
        return out;
    }
}
