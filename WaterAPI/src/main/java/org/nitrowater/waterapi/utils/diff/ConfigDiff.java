package org.nitrowater.waterapi.utils.diff;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public final class ConfigDiff {
    private final String path;
    private final DiffType type;
    private final Object oldValue;
    private final Object newValue;
}
