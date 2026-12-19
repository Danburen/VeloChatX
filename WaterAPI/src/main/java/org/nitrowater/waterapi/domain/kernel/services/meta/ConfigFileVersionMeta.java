package org.nitrowater.waterapi.domain.kernel.services.meta;

import lombok.Getter;
import org.nitrowater.waterapi.domain.shared.common.SemVer;

@Getter
public final class ConfigFileVersionMeta {
    private final String basename;
    private final SemVer currentVersion;
    private final SemVer latestVersion;
    private final boolean isLatest;

    public ConfigFileVersionMeta(String basename, SemVer currentVersion, SemVer latestVersion, boolean isLatest) {
        this.currentVersion = currentVersion;
        this.latestVersion = latestVersion;
        this.basename = basename;
        this.isLatest = isLatest;
    }
}
