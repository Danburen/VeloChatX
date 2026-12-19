package org.nitrowater.waterapi.domain.kernel;

import lombok.Getter;
import org.nitrowater.waterapi.domain.shared.config.ConfigKey;

@Getter
public enum KernelConfigKey implements ConfigKey {
    CHECK_UPDATE("check-update.enable", true),
    UPDATE_AUTO_DOWNLOAD("check-update.auto-download", false),;

    private final String key;
    private final Object defaultValue;

    KernelConfigKey(String key, Object defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }
}
