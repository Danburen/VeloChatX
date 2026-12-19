package org.nitrowater.waterapi.domain.kernel.services.meta;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.util.List;

@Getter
@RequiredArgsConstructor
public final class ConfigDiffMeta {
    private final String basename;
    private final List<ConfigDiff> configDiffs;
}
