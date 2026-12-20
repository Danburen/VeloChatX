package cn.nitrowater.waterapi.domain.kernel.services.meta;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import cn.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.util.List;

@Getter
@RequiredArgsConstructor
public final class ConfigDiffMeta {
    private final String basename;
    private final List<ConfigDiff> configDiffs;
}
