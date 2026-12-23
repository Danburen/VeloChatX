package cn.nitrowater.waterapi.domain.config.application;

import cn.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.util.List;

/**
 * Result of a config self-update.
 * <p>{@code diffs} only contains key/value differences (the same scope as
 * {@link ConfigFileUpdater#diff(String)}); {@code changed} also covers comment-only
 * supplements, so callers can tell whether the file was actually rewritten.</p>
 *
 * @param diffs   key/value differences applied (empty for comment-only updates)
 * @param changed whether the on-disk file was rewritten
 * @since 2.2.2
 */
public record ConfigUpdateResult(List<ConfigDiff> diffs, boolean changed) {

    public ConfigUpdateResult {
        diffs = diffs == null ? List.of() : List.copyOf(diffs);
    }

    public static ConfigUpdateResult none() {
        return new ConfigUpdateResult(List.of(), false);
    }

    public static ConfigUpdateResult changed(List<ConfigDiff> diffs) {
        return new ConfigUpdateResult(diffs, true);
    }
}
